package com.ejet.partner.withdrawal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerPayee;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.partner.mapper.PartnerPayeeMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.settlement.entity.SettlementPolicy;
import com.ejet.partner.settlement.service.SettlementService;
import com.ejet.partner.system.service.AuditService;
import com.ejet.partner.withdrawal.entity.PaymentVoucher;
import com.ejet.partner.withdrawal.entity.Withdrawal;
import com.ejet.partner.withdrawal.entity.WithdrawalReview;
import com.ejet.partner.withdrawal.mapper.PaymentVoucherMapper;
import com.ejet.partner.withdrawal.mapper.WithdrawalMapper;
import com.ejet.partner.withdrawal.mapper.WithdrawalReviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class WithdrawalService {
    private final WithdrawalMapper withdrawalMapper;
    private final WithdrawalReviewMapper reviewMapper;
    private final PaymentVoucherMapper voucherMapper;
    private final PartnerMapper partnerMapper;
    private final PartnerPayeeMapper payeeMapper;
    private final SettlementService settlementService;
    private final LedgerService ledgerService;
    private final AuditService auditService;

    /**
     * Partner requests withdrawal:
     * - Idempotent by (partnerId, idempotencyKey) (WDR-03)
     * - Checks window, min/max, partner status, verified payee, recovery==0 (WDR-01)
     * - Atomically freezes balance under SELECT ... FOR UPDATE (WDR-02)
     * - Saves immutable encrypted/masked payee snapshot
     */
    @Transactional
    public Withdrawal requestWithdrawal(Long partnerId, BigDecimal amount, Long payeeId,
                                        String idempotencyKey, Instant nowInstant) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw BizException.badRequest("幂等键 idempotencyKey 不能为空");
        }
        Withdrawal existing = withdrawalMapper.selectOne(new LambdaQueryWrapper<Withdrawal>()
                .eq(Withdrawal::getPartnerId, partnerId)
                .eq(Withdrawal::getIdempotencyKey, idempotencyKey.trim()));
        if (existing != null) {
            return existing;
        }

        amount = MoneyUtils.scale2(amount);
        if (!MoneyUtils.isPositive(amount)) {
            throw BizException.badRequest("提现金额必须大于 0");
        }

        Partner partner = partnerMapper.selectById(partnerId);
        if (partner == null || !"ACTIVE".equals(partner.getStatus()) || Boolean.TRUE.equals(partner.getRiskFrozen())) {
            throw BizException.forbidden("伙伴账号未启用或处于风险冻结状态，禁止提现");
        }

        PartnerPayee payee = payeeMapper.selectById(payeeId);
        if (payee == null || !partnerId.equals(payee.getPartnerId()) || !"VERIFIED".equals(payee.getStatus())) {
            throw BizException.badRequest("收款账户无效或尚未通过财务审核");
        }

        SettlementPolicy policy = settlementService.getActivePolicy();
        Instant effectiveNow = nowInstant != null ? nowInstant : Instant.now();
        if (!settlementService.isWithdrawalWindowOpen(policy, effectiveNow)) {
            throw BizException.badRequest("当前不在提现开放窗口期（每月 " + policy.getWindowStartDay() + "–" + policy.getWindowEndDay() + " 日）");
        }
        if (amount.compareTo(policy.getMinAmount()) < 0) {
            throw BizException.badRequest("提现金额低于最低限额: " + policy.getMinAmount());
        }
        if (amount.compareTo(policy.getMaxAmount()) > 0) {
            throw BizException.badRequest("提现金额超出单次上限: " + policy.getMaxAmount());
        }

        PartnerBalance bal = ledgerService.getBalance(partnerId);
        if (MoneyUtils.isPositive(bal.getRecovery())) {
            throw BizException.conflict("当前存在待抵扣金额（" + bal.getRecovery() + "），暂不可申请提现");
        }

        Long actorId = SecurityUtils.currentUserId();
        Withdrawal w = new Withdrawal();
        w.setWithdrawalNo("WDR-" + System.currentTimeMillis() + "-" + (100 + new Random().nextInt(900)));
        w.setPartnerId(partnerId);
        w.setPayeeId(payeeId);
        w.setRequestedAmount(amount);
        w.setDeductionAmount(MoneyUtils.ZERO);
        w.setPaidAmount(MoneyUtils.ZERO);
        w.setAccountSnapshotEncrypted(payee.getEncryptedAccount());
        w.setAccountSnapshotMasked(payee.getBank() + " / " + payee.getHolder() + " / " + payee.getAccountMasked());
        w.setState("REQUESTED");
        w.setIdempotencyKey(idempotencyKey.trim());
        w.setRequestAt(LocalDateTime.ofInstant(effectiveNow, ZoneOffset.UTC));
        w.setCreatedBy(actorId);
        withdrawalMapper.insert(w);

        // Concurrency-safe balance lock & freeze (throws 409 and rolls back insert if insufficient)
        ledgerService.postFreeze(partnerId, w.getId(), amount, "WDR_FREEZE:" + w.getId());

        auditService.record("WITHDRAWAL_REQUEST", "withdrawal", w.getId(), null,
                Map.of("withdrawalNo", w.getWithdrawalNo(), "amount", amount, "maskedAccount", w.getAccountSnapshotMasked()),
                "业务员申请提现");
        return sanitizeForPartner(w);
    }

    @Transactional
    public Withdrawal cancelWithdrawal(Long partnerId, Long withdrawalId) {
        Withdrawal w = withdrawalMapper.selectByIdForUpdate(withdrawalId);
        if (w == null || !partnerId.equals(w.getPartnerId())) {
            throw BizException.notFound("资源不存在");
        }
        if (!"REQUESTED".equals(w.getState())) {
            throw BizException.conflict("仅待审核状态的提现申请允许撤回");
        }
        w.setState("CANCELLED");
        w.setReason("申请人主动撤回");
        withdrawalMapper.updateById(w);

        ledgerService.postUnfreeze(partnerId, w.getId(), w.getRequestedAmount(),
                "WDR_UNFREEZE:" + w.getId(), "申请人撤回提现解冻");
        recordReview(w.getId(), "CANCEL", SecurityUtils.currentUserId(), "申请人撤回");
        auditService.record("WITHDRAWAL_CANCEL", "withdrawal", w.getId(),
                Map.of("state", "REQUESTED"), Map.of("state", "CANCELLED"), "申请人撤回提现");
        return sanitizeForPartner(w);
    }

    @Transactional
    public Withdrawal approveWithdrawal(Long withdrawalId, String note) {
        Withdrawal w = withdrawalMapper.selectByIdForUpdate(withdrawalId);
        if (w == null) throw BizException.notFound("提现单不存在");
        if (!"REQUESTED".equals(w.getState())) {
            throw BizException.conflict("当前状态不允许审批通过: " + w.getState());
        }
        Long reviewerId = SecurityUtils.currentUserId();
        Partner partner = partnerMapper.selectById(w.getPartnerId());
        if (partner != null && reviewerId.equals(partner.getUserId())) {
            auditService.record("WITHDRAWAL_SELF_APPROVE_DENIED", "withdrawal", withdrawalId, null, null, "禁止自审");
            throw BizException.forbidden("禁止申请人自审提现单");
        }

        w.setState("PAYMENT_PENDING");
        w.setApprovedBy(reviewerId);
        w.setApprovedAt(LocalDateTime.now(ZoneOffset.UTC));
        withdrawalMapper.updateById(w);

        recordReview(w.getId(), "APPROVE", reviewerId, note);
        auditService.record("WITHDRAWAL_APPROVE", "withdrawal", w.getId(),
                Map.of("state", "REQUESTED"), Map.of("state", "PAYMENT_PENDING"), note);
        return sanitizeForPartner(w);
    }

    @Transactional
    public Withdrawal rejectWithdrawal(Long withdrawalId, String reason) {
        if (reason == null || reason.isBlank()) throw BizException.badRequest("拒绝提现必须填写原因");
        Withdrawal w = withdrawalMapper.selectByIdForUpdate(withdrawalId);
        if (w == null) throw BizException.notFound("提现单不存在");
        if (!List.of("REQUESTED", "APPROVED", "PAYMENT_PENDING", "PAYMENT_REVIEW").contains(w.getState())) {
            throw BizException.conflict("当前状态不允许拒绝: " + w.getState());
        }
        String before = w.getState();
        w.setState("REJECTED");
        w.setReason(reason);
        withdrawalMapper.updateById(w);

        ledgerService.postUnfreeze(w.getPartnerId(), w.getId(), w.getRequestedAmount(),
                "WDR_UNFREEZE:" + w.getId(), "提现拒绝解冻: " + reason);
        recordReview(w.getId(), "REJECT", SecurityUtils.currentUserId(), reason);
        auditService.record("WITHDRAWAL_REJECT", "withdrawal", w.getId(),
                Map.of("state", before), Map.of("state", "REJECTED"), reason);
        return sanitizeForPartner(w);
    }

    /**
     * Marks withdrawal as PAYMENT_REVIEW when offline payout status is uncertain (WDR-07).
     * Funds remain FROZEN; neither auto-unfreeze nor re-payment is allowed until finance resolves.
     */
    @Transactional
    public Withdrawal markPaymentReview(Long withdrawalId, String reason) {
        if (reason == null || reason.isBlank()) throw BizException.badRequest("标记异常待核实必须填写原因");
        Withdrawal w = withdrawalMapper.selectByIdForUpdate(withdrawalId);
        if (w == null) throw BizException.notFound("提现单不存在");
        if (!List.of("APPROVED", "PAYMENT_PENDING").contains(w.getState())) {
            throw BizException.conflict("当前状态不允许转入待核实: " + w.getState());
        }
        w.setState("PAYMENT_REVIEW");
        w.setReason(reason);
        withdrawalMapper.updateById(w);

        recordReview(w.getId(), "MARK_PAYMENT_REVIEW", SecurityUtils.currentUserId(), reason);
        auditService.record("WITHDRAWAL_PAYMENT_REVIEW", "withdrawal", w.getId(),
                null, Map.of("state", "PAYMENT_REVIEW"), reason);
        return sanitizeForPartner(w);
    }

    /**
     * Finance records offline bank transfer payment voucher:
     * - Enforces separation of duties (payer != approver when dual review enabled) (WDR-05)
     * - Rejects PAYMENT_REVIEW state (WDR-07)
     * - Idempotent on duplicate voucher submission for same withdrawal (WDR-06)
     * - Enforces requestedAmount == actualAmount + deductionAmount
     */
    @Transactional
    public PaymentVoucher recordPayment(Long withdrawalId, String transactionNo, BigDecimal actualAmount,
                                        BigDecimal deductionAmount, Long proofFileId) {
        if (transactionNo == null || transactionNo.isBlank()) {
            throw BizException.badRequest("银行转账流水号不能为空");
        }
        Withdrawal w = withdrawalMapper.selectByIdForUpdate(withdrawalId);
        if (w == null) throw BizException.notFound("提现单不存在");

        // Idempotency check if already PAID with same transactionNo (WDR-06)
        if ("PAID".equals(w.getState())) {
            PaymentVoucher existing = voucherMapper.selectOne(
                    new LambdaQueryWrapper<PaymentVoucher>().eq(PaymentVoucher::getWithdrawalId, withdrawalId));
            if (existing != null && existing.getTransactionNo().equals(transactionNo.trim())) {
                return existing;
            }
            throw BizException.conflict("该提现单已完成支付，禁止重复登记付款");
        }

        if ("PAYMENT_REVIEW".equals(w.getState())) {
            throw BizException.conflict("提现单处于付款待核实状态（PAYMENT_REVIEW），禁止直接打款或重付");
        }
        if (!List.of("APPROVED", "PAYMENT_PENDING").contains(w.getState())) {
            throw BizException.conflict("提现单尚未审批通过，禁止登记付款: " + w.getState());
        }

        Long payerId = SecurityUtils.currentUserId();
        SettlementPolicy policy = settlementService.getActivePolicy();
        if (Boolean.TRUE.equals(policy.getRequireDualReview()) && payerId.equals(w.getApprovedBy())) {
            auditService.record("WITHDRAWAL_DUAL_REVIEW_DENIED", "withdrawal", withdrawalId, null, null, "审付分离校验拦截");
            throw BizException.forbidden("开启双人复核时，付款登记人与审批人不得为同一人");
        }

        BigDecimal paid = MoneyUtils.scale2(actualAmount);
        BigDecimal ded = MoneyUtils.scale2(deductionAmount);
        if (paid.add(ded).compareTo(w.getRequestedAmount()) != 0) {
            throw BizException.badRequest("实付金额 + 扣减金额必须等于申请金额: " + w.getRequestedAmount());
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        PaymentVoucher voucher = new PaymentVoucher();
        voucher.setWithdrawalId(withdrawalId);
        voucher.setTransactionNo(transactionNo.trim());
        voucher.setActualAmount(paid);
        voucher.setDeductionAmount(ded);
        voucher.setProofFileId(proofFileId);
        voucher.setVerifiedBy(payerId);
        voucher.setPaidAt(now);
        voucher.setCreatedBy(payerId);
        voucherMapper.insert(voucher);

        ledgerService.postPayout(w.getPartnerId(), w.getId(), paid, ded,
                "WDR_PAID:" + w.getId(), "线下银行转账登记 (" + transactionNo.trim() + ")");

        w.setPaidAmount(paid);
        w.setDeductionAmount(ded);
        w.setState("PAID");
        w.setPaidAt(now);
        withdrawalMapper.updateById(w);

        recordReview(w.getId(), "RECORD_PAYMENT", payerId, "流水号: " + transactionNo.trim());
        auditService.record("WITHDRAWAL_PAID", "withdrawal", w.getId(),
                Map.of("state", "PAYMENT_PENDING"),
                Map.of("state", "PAID", "transactionNo", transactionNo.trim(), "paidAmount", paid, "deduction", ded),
                "财务登记已付款凭证");
        return voucher;
    }

    public List<Withdrawal> listForPartner(Long partnerId) {
        return withdrawalMapper.selectList(new LambdaQueryWrapper<Withdrawal>()
                .eq(Withdrawal::getPartnerId, partnerId)
                .orderByDesc(Withdrawal::getRequestAt))
                .stream().map(this::sanitizeForPartner).toList();
    }

    public Withdrawal getForPartner(Long partnerId, Long id) {
        Withdrawal w = withdrawalMapper.selectOne(new LambdaQueryWrapper<Withdrawal>()
                .eq(Withdrawal::getId, id).eq(Withdrawal::getPartnerId, partnerId));
        if (w == null) throw BizException.notFound("资源不存在");
        return sanitizeForPartner(w);
    }

    public List<Withdrawal> listAllForAdmin(String state) {
        LambdaQueryWrapper<Withdrawal> qw = new LambdaQueryWrapper<Withdrawal>().orderByDesc(Withdrawal::getRequestAt);
        if (state != null && !state.isBlank()) qw.eq(Withdrawal::getState, state);
        return withdrawalMapper.selectList(qw).stream().map(this::sanitizeForPartner).toList();
    }

    private Withdrawal sanitizeForPartner(Withdrawal w) {
        w.setAccountSnapshotEncrypted(null);
        return w;
    }

    private void recordReview(Long withdrawalId, String action, Long reviewerId, String note) {
        WithdrawalReview r = new WithdrawalReview();
        r.setWithdrawalId(withdrawalId);
        r.setAction(action);
        r.setReviewerId(reviewerId);
        r.setNote(note);
        r.setHappenedAt(LocalDateTime.now(ZoneOffset.UTC));
        r.setCreatedBy(reviewerId);
        reviewMapper.insert(r);
    }
}

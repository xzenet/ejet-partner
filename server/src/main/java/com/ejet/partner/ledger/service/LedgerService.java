package com.ejet.partner.ledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.ledger.entity.CommissionEntry;
import com.ejet.partner.ledger.entity.CommissionJournal;
import com.ejet.partner.ledger.entity.JournalReconcileMark;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.mapper.CommissionEntryMapper;
import com.ejet.partner.ledger.mapper.CommissionJournalMapper;
import com.ejet.partner.ledger.mapper.JournalReconcileMarkMapper;
import com.ejet.partner.ledger.mapper.PartnerBalanceMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.withdrawal.entity.Withdrawal;
import com.ejet.partner.withdrawal.mapper.WithdrawalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class LedgerService {
    public static final String BUCKET_SOURCE = "SOURCE";
    public static final String BUCKET_PENDING = "PENDING";
    public static final String BUCKET_AVAILABLE = "AVAILABLE";
    public static final String BUCKET_FROZEN = "FROZEN";
    public static final String BUCKET_PAID = "PAID";
    public static final String BUCKET_RECOVERY = "RECOVERY";
    public static final String BUCKET_DEDUCTION = "DEDUCTION";

    private final CommissionJournalMapper journalMapper;
    private final CommissionEntryMapper entryMapper;
    private final JournalReconcileMarkMapper reconcileMarkMapper;
    private final PartnerBalanceMapper balanceMapper;
    private final WithdrawalMapper withdrawalMapper;

    public PartnerBalance getBalance(Long partnerId) {
        PartnerBalance bal = balanceMapper.selectById(partnerId);
        if (bal == null) {
            bal = new PartnerBalance();
            bal.setPartnerId(partnerId);
            bal.setPending(MoneyUtils.ZERO);
            bal.setAvailable(MoneyUtils.ZERO);
            bal.setFrozen(MoneyUtils.ZERO);
            bal.setPaid(MoneyUtils.ZERO);
            bal.setRecovery(MoneyUtils.ZERO);
            bal.setDeduction(MoneyUtils.ZERO);
        }
        return bal;
    }

    /**
     * Posts a positive receipt accrual (SOURCE -> PENDING) or negative refund reversal
     * (reverses PENDING, then AVAILABLE; if frozen balance is affected, pauses withdrawals to PAYMENT_REVIEW;
     * any remaining shortfall goes to RECOVERY so AVAILABLE never becomes negative).
     */
    @Transactional
    public CommissionJournal postAccrual(Long partnerId, String sourceType, Long sourceId, Long accrualId,
                                         BigDecimal signedAmount, String idempotencyKey, String reason) {
        signedAmount = MoneyUtils.scale2(signedAmount);
        if (signedAmount.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        CommissionJournal existing = journalMapper.selectOne(
                new LambdaQueryWrapper<CommissionJournal>().eq(CommissionJournal::getIdempotencyKey, idempotencyKey));
        if (existing != null) {
            return existing;
        }

        PartnerBalance bal = lockBalance(partnerId);
        List<EntrySpec> specs = new ArrayList<>();

        if (signedAmount.compareTo(BigDecimal.ZERO) > 0) {
            specs.add(new EntrySpec(BUCKET_SOURCE, signedAmount.negate(), accrualId));
            specs.add(new EntrySpec(BUCKET_PENDING, signedAmount, accrualId));
        } else {
            BigDecimal toReverse = signedAmount.abs();
            // 1. Offset PENDING first
            BigDecimal fromPending = MoneyUtils.min(toReverse, bal.getPending());
            if (MoneyUtils.isPositive(fromPending)) {
                specs.add(new EntrySpec(BUCKET_PENDING, fromPending.negate(), accrualId));
                specs.add(new EntrySpec(BUCKET_SOURCE, fromPending, accrualId));
                toReverse = toReverse.subtract(fromPending);
            }
            // 2. Offset AVAILABLE next
            if (MoneyUtils.isPositive(toReverse)) {
                BigDecimal fromAvailable = MoneyUtils.min(toReverse, bal.getAvailable());
                if (MoneyUtils.isPositive(fromAvailable)) {
                    specs.add(new EntrySpec(BUCKET_AVAILABLE, fromAvailable.negate(), accrualId));
                    specs.add(new EntrySpec(BUCKET_SOURCE, fromAvailable, accrualId));
                    toReverse = toReverse.subtract(fromAvailable);
                }
            }
            // 3. If still remaining and partner has FROZEN balance, pause active withdrawals (FIN-07)
            if (MoneyUtils.isPositive(toReverse) && MoneyUtils.isPositive(bal.getFrozen())) {
                List<Withdrawal> activeWithdrawals = withdrawalMapper.selectList(
                        new LambdaQueryWrapper<Withdrawal>()
                                .eq(Withdrawal::getPartnerId, partnerId)
                                .in(Withdrawal::getState, List.of("REQUESTED", "APPROVED", "PAYMENT_PENDING")));
                for (Withdrawal w : activeWithdrawals) {
                    Withdrawal locked = withdrawalMapper.selectByIdForUpdate(w.getId());
                    if (locked != null && List.of("REQUESTED", "APPROVED", "PAYMENT_PENDING").contains(locked.getState())) {
                        locked.setState("PAYMENT_REVIEW");
                        locked.setReason("退款冲减涉及已冻结余额，暂停付款待财务复核");
                        withdrawalMapper.updateById(locked);
                    }
                }
            }
            // 4. Record remaining shortfall in RECOVERY (never let AVAILABLE go negative, never delete PAID)
            if (MoneyUtils.isPositive(toReverse)) {
                specs.add(new EntrySpec(BUCKET_RECOVERY, toReverse, accrualId));
                specs.add(new EntrySpec(BUCKET_SOURCE, toReverse.negate(), accrualId));
            }
        }

        return writeJournalAndUpdateProjection(partnerId,
                signedAmount.compareTo(BigDecimal.ZERO) > 0 ? "ACCRUAL" : "REFUND_REVERSAL",
                sourceType, sourceId, idempotencyKey, reason, bal, specs);
    }

    /**
     * Releases PENDING to AVAILABLE during settlement approval, automatically offsetting RECOVERY first.
     */
    @Transactional
    public CommissionJournal postSettlement(Long partnerId, Long batchId, BigDecimal settleAmount,
                                            String idempotencyKey, String reason) {
        settleAmount = MoneyUtils.scale2(settleAmount);
        if (!MoneyUtils.isPositive(settleAmount)) {
            return null;
        }
        CommissionJournal existing = journalMapper.selectOne(
                new LambdaQueryWrapper<CommissionJournal>().eq(CommissionJournal::getIdempotencyKey, idempotencyKey));
        if (existing != null) return existing;

        PartnerBalance bal = lockBalance(partnerId);
        BigDecimal effectivePending = MoneyUtils.min(settleAmount, bal.getPending());
        if (!MoneyUtils.isPositive(effectivePending)) {
            return null;
        }

        List<EntrySpec> specs = new ArrayList<>();
        BigDecimal remaining = effectivePending;

        // Auto-offset RECOVERY first
        if (MoneyUtils.isPositive(bal.getRecovery())) {
            BigDecimal offset = MoneyUtils.min(remaining, bal.getRecovery());
            if (MoneyUtils.isPositive(offset)) {
                specs.add(new EntrySpec(BUCKET_PENDING, offset.negate(), null));
                specs.add(new EntrySpec(BUCKET_RECOVERY, offset.negate(), null));
                specs.add(new EntrySpec(BUCKET_SOURCE, offset.multiply(BigDecimal.valueOf(2)), null));
                remaining = remaining.subtract(offset);
            }
        }
        if (MoneyUtils.isPositive(remaining)) {
            specs.add(new EntrySpec(BUCKET_PENDING, remaining.negate(), null));
            specs.add(new EntrySpec(BUCKET_AVAILABLE, remaining, null));
        }

        return writeJournalAndUpdateProjection(partnerId, "SETTLEMENT", "SETTLEMENT_BATCH", batchId,
                idempotencyKey, reason, bal, specs);
    }

    @Transactional
    public CommissionJournal postFreeze(Long partnerId, Long withdrawalId, BigDecimal amount, String idempotencyKey) {
        amount = MoneyUtils.scale2(amount);
        CommissionJournal existing = journalMapper.selectOne(
                new LambdaQueryWrapper<CommissionJournal>().eq(CommissionJournal::getIdempotencyKey, idempotencyKey));
        if (existing != null) return existing;

        PartnerBalance bal = lockBalance(partnerId);
        if (bal.getAvailable().compareTo(amount) < 0) {
            throw BizException.conflict("可用余额不足，当前可提现: " + bal.getAvailable());
        }
        List<EntrySpec> specs = List.of(
                new EntrySpec(BUCKET_AVAILABLE, amount.negate(), null),
                new EntrySpec(BUCKET_FROZEN, amount, null)
        );
        return writeJournalAndUpdateProjection(partnerId, "WITHDRAWAL_FREEZE", "WITHDRAWAL", withdrawalId,
                idempotencyKey, "提现申请冻结余额", bal, specs);
    }

    @Transactional
    public CommissionJournal postUnfreeze(Long partnerId, Long withdrawalId, BigDecimal amount,
                                          String idempotencyKey, String reason) {
        amount = MoneyUtils.scale2(amount);
        CommissionJournal existing = journalMapper.selectOne(
                new LambdaQueryWrapper<CommissionJournal>().eq(CommissionJournal::getIdempotencyKey, idempotencyKey));
        if (existing != null) return existing;

        PartnerBalance bal = lockBalance(partnerId);
        if (bal.getFrozen().compareTo(amount) < 0) {
            throw BizException.conflict("冻结余额不足，无法解冻");
        }
        List<EntrySpec> specs = List.of(
                new EntrySpec(BUCKET_FROZEN, amount.negate(), null),
                new EntrySpec(BUCKET_AVAILABLE, amount, null)
        );
        return writeJournalAndUpdateProjection(partnerId, "WITHDRAWAL_UNFREEZE", "WITHDRAWAL", withdrawalId,
                idempotencyKey, reason, bal, specs);
    }

    @Transactional
    public CommissionJournal postPayout(Long partnerId, Long withdrawalId, BigDecimal paidAmount,
                                        BigDecimal deductionAmount, String idempotencyKey, String reason) {
        paidAmount = MoneyUtils.scale2(paidAmount);
        deductionAmount = MoneyUtils.scale2(deductionAmount);
        BigDecimal total = MoneyUtils.scale2(paidAmount.add(deductionAmount));

        CommissionJournal existing = journalMapper.selectOne(
                new LambdaQueryWrapper<CommissionJournal>().eq(CommissionJournal::getIdempotencyKey, idempotencyKey));
        if (existing != null) return existing;

        PartnerBalance bal = lockBalance(partnerId);
        if (bal.getFrozen().compareTo(total) < 0) {
            throw BizException.conflict("冻结余额不足，无法完成付款扣减");
        }

        List<EntrySpec> specs = new ArrayList<>();
        specs.add(new EntrySpec(BUCKET_FROZEN, total.negate(), null));
        if (MoneyUtils.isPositive(paidAmount)) {
            specs.add(new EntrySpec(BUCKET_PAID, paidAmount, null));
        }
        if (MoneyUtils.isPositive(deductionAmount)) {
            specs.add(new EntrySpec(BUCKET_DEDUCTION, deductionAmount, null));
        }
        return writeJournalAndUpdateProjection(partnerId, "WITHDRAWAL_PAID", "WITHDRAWAL", withdrawalId,
                idempotencyKey, reason, bal, specs);
    }

    private PartnerBalance lockBalance(Long partnerId) {
        PartnerBalance bal = balanceMapper.selectByPartnerIdForUpdate(partnerId);
        if (bal == null) {
            bal = new PartnerBalance();
            bal.setPartnerId(partnerId);
            bal.setPending(MoneyUtils.ZERO);
            bal.setAvailable(MoneyUtils.ZERO);
            bal.setFrozen(MoneyUtils.ZERO);
            bal.setPaid(MoneyUtils.ZERO);
            bal.setRecovery(MoneyUtils.ZERO);
            bal.setDeduction(MoneyUtils.ZERO);
            balanceMapper.insert(bal);
            bal = balanceMapper.selectByPartnerIdForUpdate(partnerId);
        }
        return bal;
    }

    private CommissionJournal writeJournalAndUpdateProjection(
            Long partnerId, String eventType, String sourceType, Long sourceId,
            String idempotencyKey, String reason, PartnerBalance bal, List<EntrySpec> specs) {

        BigDecimal sum = specs.stream().map(EntrySpec::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalStateException("Double-entry invariant violated! Sum=" + sum);
        }

        Long actorId = null;
        try { actorId = SecurityUtils.currentUserId(); } catch (Exception ignored) {}

        CommissionJournal journal = new CommissionJournal();
        journal.setJournalNo("JRN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        journal.setPartnerId(partnerId);
        journal.setEventType(eventType);
        journal.setSourceType(sourceType);
        journal.setSourceId(sourceId);
        journal.setIdempotencyKey(idempotencyKey);
        journal.setOccurredAt(LocalDateTime.now(ZoneOffset.UTC));
        journal.setReason(reason);
        journal.setCreatedBy(actorId);
        journalMapper.insert(journal);

        for (EntrySpec s : specs) {
            CommissionEntry e = new CommissionEntry();
            e.setJournalId(journal.getId());
            e.setPartnerId(partnerId);
            e.setAccountBucket(s.bucket());
            e.setSignedAmount(MoneyUtils.scale2(s.amount()));
            e.setCurrency("CNY");
            e.setSourceAccrualId(s.sourceAccrualId());
            e.setCreatedBy(actorId);
            entryMapper.insert(e);

            switch (s.bucket()) {
                case BUCKET_PENDING -> bal.setPending(MoneyUtils.scale2(bal.getPending().add(s.amount())));
                case BUCKET_AVAILABLE -> bal.setAvailable(MoneyUtils.scale2(bal.getAvailable().add(s.amount())));
                case BUCKET_FROZEN -> bal.setFrozen(MoneyUtils.scale2(bal.getFrozen().add(s.amount())));
                case BUCKET_PAID -> bal.setPaid(MoneyUtils.scale2(bal.getPaid().add(s.amount())));
                case BUCKET_RECOVERY -> bal.setRecovery(MoneyUtils.scale2(bal.getRecovery().add(s.amount())));
                case BUCKET_DEDUCTION -> bal.setDeduction(MoneyUtils.scale2(bal.getDeduction().add(s.amount())));
                default -> {}
            }
        }
        balanceMapper.updateById(bal);
        return journal;
    }

    /**
     * Verifies AUD-02:
     * 1) Every commission_journal has SUM(commission_entry.signed_amount) == 0.
     * 2) Rebuilt balance per partner from commission_entry matches partner_balance projection.
     */
    public Map<String, Object> reconcileAll() {
        List<Map<String, Object>> unbalanced = entryMapper.findUnbalancedJournals();
        List<PartnerBalance> allBalances = balanceMapper.selectList(null);
        List<Map<String, Object>> mismatches = new ArrayList<>();

        for (PartnerBalance bal : allBalances) {
            Map<String, BigDecimal> rebuilt = rebuildPartnerBuckets(bal.getPartnerId());
            boolean match = eq(bal.getPending(), rebuilt.getOrDefault(BUCKET_PENDING, MoneyUtils.ZERO))
                    && eq(bal.getAvailable(), rebuilt.getOrDefault(BUCKET_AVAILABLE, MoneyUtils.ZERO))
                    && eq(bal.getFrozen(), rebuilt.getOrDefault(BUCKET_FROZEN, MoneyUtils.ZERO))
                    && eq(bal.getPaid(), rebuilt.getOrDefault(BUCKET_PAID, MoneyUtils.ZERO))
                    && eq(bal.getRecovery(), rebuilt.getOrDefault(BUCKET_RECOVERY, MoneyUtils.ZERO))
                    && eq(bal.getDeduction(), rebuilt.getOrDefault(BUCKET_DEDUCTION, MoneyUtils.ZERO));
            if (!match) {
                mismatches.add(Map.of("partnerId", bal.getPartnerId(), "projection", bal, "rebuilt", rebuilt));
            }
        }

        boolean healthy = unbalanced.isEmpty() && mismatches.isEmpty();
        return Map.of(
                "healthy", healthy,
                "unbalancedJournals", unbalanced,
                "projectionMismatches", mismatches,
                "checkedPartners", allBalances.size(),
                "checkedAtUtc", LocalDateTime.now(ZoneOffset.UTC).toString()
        );
    }

    public Map<String, BigDecimal> rebuildPartnerBuckets(Long partnerId) {
        List<Map<String, Object>> rows = entryMapper.sumByBucketForPartner(partnerId);
        Map<String, BigDecimal> map = new HashMap<>();
        for (Map<String, Object> r : rows) {
            String bucket = String.valueOf(r.get("account_bucket"));
            BigDecimal total = MoneyUtils.scale2(new BigDecimal(String.valueOf(r.get("total"))));
            map.put(bucket, total);
        }
        return map;
    }

    public List<CommissionJournal> listJournalsForPartner(Long partnerId, String month) {
        LambdaQueryWrapper<CommissionJournal> qw = new LambdaQueryWrapper<CommissionJournal>()
                .eq(CommissionJournal::getPartnerId, partnerId)
                .orderByDesc(CommissionJournal::getOccurredAt);
        if (month != null && month.matches("\\d{4}-\\d{2}")) {
            LocalDateTime start = LocalDateTime.parse(month + "-01T00:00:00");
            qw.ge(CommissionJournal::getOccurredAt, start).lt(CommissionJournal::getOccurredAt, start.plusMonths(1));
        }
        return journalMapper.selectList(qw);
    }

    /**
     * Posts PROJECT_SETTLE_ADJ for integration/software final cost settlement.
     * Positive delta supplements AVAILABLE; negative delta safely deducts PENDING -> AVAILABLE -> RECOVERY.
     */
    @Transactional
    public CommissionJournal postProjectSettleAdjustment(Long partnerId, Long orderId, BigDecimal delta,
                                                         String idempotencyKey, String reason) {
        delta = MoneyUtils.scale2(delta);
        if (delta.compareTo(BigDecimal.ZERO) == 0) return null;
        CommissionJournal existing = journalMapper.selectOne(
                new LambdaQueryWrapper<CommissionJournal>().eq(CommissionJournal::getIdempotencyKey, idempotencyKey));
        if (existing != null) return existing;

        if (delta.compareTo(BigDecimal.ZERO) > 0) {
            PartnerBalance bal = lockBalance(partnerId);
            List<EntrySpec> specs = List.of(
                    new EntrySpec(BUCKET_SOURCE, delta.negate(), null),
                    new EntrySpec(BUCKET_AVAILABLE, delta, null)
            );
            return writeJournalAndUpdateProjection(partnerId, "PROJECT_SETTLE_ADJ", "SALES_ORDER", orderId,
                    idempotencyKey, reason, bal, specs);
        }
        return postAccrual(partnerId, "PROJECT_SETTLE_ADJ", orderId, null, delta, idempotencyKey, reason);
    }

    /**
     * Lists double-entry journals with expanded entries and reconciliation marks for Finance Workbench.
     */
    public List<Map<String, Object>> listJournalsWithEntries(Long partnerId, String eventType) {
        LambdaQueryWrapper<CommissionJournal> qw = new LambdaQueryWrapper<CommissionJournal>()
                .orderByDesc(CommissionJournal::getId)
                .last("LIMIT 100");
        if (partnerId != null) qw.eq(CommissionJournal::getPartnerId, partnerId);
        if (eventType != null && !eventType.isBlank()) qw.eq(CommissionJournal::getEventType, eventType);

        List<CommissionJournal> journals = journalMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        for (CommissionJournal j : journals) {
            List<CommissionEntry> entries = entryMapper.selectList(
                    new LambdaQueryWrapper<CommissionEntry>().eq(CommissionEntry::getJournalId, j.getId()));
            BigDecimal netSum = entries.stream().map(CommissionEntry::getSignedAmount).reduce(MoneyUtils.ZERO, BigDecimal::add);
            JournalReconcileMark mark = reconcileMarkMapper.selectById(j.getId());

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", j.getId());
            m.put("journalNo", j.getJournalNo());
            m.put("partnerId", j.getPartnerId());
            m.put("eventType", j.getEventType());
            m.put("sourceType", j.getSourceType());
            m.put("sourceId", j.getSourceId());
            m.put("idempotencyKey", j.getIdempotencyKey());
            m.put("occurredAt", j.getOccurredAt());
            m.put("reason", j.getReason());
            m.put("entries", entries);
            m.put("netSum", MoneyUtils.scale2(netSum));
            m.put("balanced", netSum.compareTo(BigDecimal.ZERO) == 0);
            m.put("reconciledFlag", mark != null ? mark.getReconciledFlag() : 0);
            m.put("reconcileRemark", mark != null ? mark.getReconcileRemark() : null);
            result.add(m);
        }
        return result;
    }

    /**
     * Marks a journal reconciled/flagged in separate table (never executes UPDATE on commission_journal).
     */
    @Transactional
    public JournalReconcileMark markReconciled(Long journalId, Integer flag, String remark) {
        CommissionJournal j = journalMapper.selectById(journalId);
        if (j == null) throw BizException.notFound("账本流水不存在");
        JournalReconcileMark mark = reconcileMarkMapper.selectById(journalId);
        Long actorId = SecurityUtils.currentUserId();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (mark == null) {
            mark = new JournalReconcileMark();
            mark.setJournalId(journalId);
            mark.setReconciledFlag(flag == null ? 1 : flag);
            mark.setReconcileRemark(remark);
            mark.setCheckedBy(actorId);
            mark.setCheckedAt(now);
            reconcileMarkMapper.insert(mark);
        } else {
            mark.setReconciledFlag(flag == null ? 1 : flag);
            mark.setReconcileRemark(remark);
            mark.setCheckedBy(actorId);
            mark.setCheckedAt(now);
            reconcileMarkMapper.updateById(mark);
        }
        return mark;
    }

    private boolean eq(BigDecimal a, BigDecimal b) {
        return MoneyUtils.scale2(a).compareTo(MoneyUtils.scale2(b)) == 0;
    }

    private record EntrySpec(String bucket, BigDecimal amount, Long sourceAccrualId) {}
}

package com.ejet.partner.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.finance.entity.Receipt;
import com.ejet.partner.finance.entity.ReceiptAllocation;
import com.ejet.partner.finance.entity.Refund;
import com.ejet.partner.finance.entity.RefundAllocation;
import com.ejet.partner.finance.mapper.ReceiptAllocationMapper;
import com.ejet.partner.finance.mapper.ReceiptMapper;
import com.ejet.partner.finance.mapper.RefundAllocationMapper;
import com.ejet.partner.finance.mapper.RefundMapper;
import com.ejet.partner.ledger.entity.CommissionAccrual;
import com.ejet.partner.ledger.mapper.CommissionAccrualMapper;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.service.IncentiveService;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.entity.SalesOrderItem;
import com.ejet.partner.sales.mapper.SalesOrderItemMapper;
import com.ejet.partner.sales.mapper.SalesOrderMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.settlement.entity.SettlementPolicy;
import com.ejet.partner.settlement.mapper.SettlementPolicyMapper;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ReceiptRefundService {
    private final ReceiptMapper receiptMapper;
    private final ReceiptAllocationMapper receiptAllocationMapper;
    private final RefundMapper refundMapper;
    private final RefundAllocationMapper refundAllocationMapper;
    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper itemMapper;
    private final CommissionAccrualMapper accrualMapper;
    private final SettlementPolicyMapper policyMapper;
    private final LedgerService ledgerService;
    private final IncentiveService incentiveService;
    private final AuditService auditService;

    @Transactional
    public Receipt createReceipt(Long orderId, BigDecimal amount, String paymentMethod,
                                 LocalDateTime receivedAt, String externalRef, Long proofFileId) {
        if (!MoneyUtils.isPositive(amount)) {
            throw BizException.badRequest("回款金额必须大于 0");
        }
        SalesOrder order = orderMapper.selectById(orderId);
        if (order == null) throw BizException.notFound("订单不存在");
        if ("DRAFT".equals(order.getStatus())) {
            throw BizException.conflict("草稿订单不允许录入回款");
        }
        if (externalRef == null || externalRef.isBlank()) {
            throw BizException.badRequest("外部凭证号不能为空");
        }

        Receipt r = new Receipt();
        r.setReceiptNo("RCP-" + System.currentTimeMillis() + "-" + (100 + new Random().nextInt(900)));
        r.setOrderId(orderId);
        r.setAmount(MoneyUtils.scale2(amount));
        r.setAllocatedAmount(MoneyUtils.ZERO);
        r.setUnallocatedAmount(MoneyUtils.ZERO);
        r.setPaymentMethod(paymentMethod == null ? "BANK_TRANSFER" : paymentMethod);
        r.setReceivedAt(receivedAt != null ? receivedAt : LocalDateTime.now(ZoneOffset.UTC));
        r.setStatus("DRAFT");
        r.setExternalRef(externalRef.trim());
        r.setProofFileId(proofFileId);
        Long creatorId = null;
        try { creatorId = SecurityUtils.currentUserId(); } catch (Exception ignored) {}
        r.setCreatedBy(creatorId);
        receiptMapper.insert(r);

        auditService.record("RECEIPT_CREATE", "receipt", r.getId(), null,
                Map.of("receiptNo", r.getReceiptNo(), "orderId", orderId, "amount", r.getAmount()), "录入回款单");
        return r;
    }

    /**
     * Finance confirms receipt:
     * - Idempotent under retry/concurrency (FIN-03)
     * - Proportional penny-accurate allocation to order items with remainder on last item (FIN-01, FIN-02)
     * - Excess over remaining receivable kept in unallocatedAmount with ZERO extra commission (FIN-04)
     * - Delta accrual = currentCumulativeAccrued - previousCumulativeAccrued
     */
    @Transactional
    public Receipt confirmReceipt(Long receiptId, Map<Long, BigDecimal> manualAllocations) {
        Receipt receipt = receiptMapper.selectByIdForUpdate(receiptId);
        if (receipt == null) throw BizException.notFound("回款单不存在");
        if ("CONFIRMED".equals(receipt.getStatus())) {
            // Idempotent return on retry (FIN-03)
            return receipt;
        }

        SalesOrder order = orderMapper.selectByIdForUpdate(receipt.getOrderId());
        List<SalesOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItem>()
                        .eq(SalesOrderItem::getOrderId, order.getId())
                        .orderByAsc(SalesOrderItem::getId));

        Map<Long, BigDecimal> allocations = computeAllocations(receipt.getAmount(), items, manualAllocations);
        BigDecimal totalAllocated = allocations.values().stream().reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal unallocated = MoneyUtils.scale2(receipt.getAmount().subtract(totalAllocated));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int unlockDelayDays = getUnlockDelayDays();
        LocalDateTime eligibleAt = now.plusDays(unlockDelayDays);
        Long actorId = null;
        try { actorId = SecurityUtils.currentUserId(); } catch (Exception ignored) {}

        for (SalesOrderItem item : items) {
            BigDecimal allocAmt = allocations.getOrDefault(item.getId(), MoneyUtils.ZERO);
            if (!MoneyUtils.isPositive(allocAmt)) continue;

            ReceiptAllocation ra = new ReceiptAllocation();
            ra.setReceiptId(receipt.getId());
            ra.setOrderItemId(item.getId());
            ra.setAmount(allocAmt);
            ra.setRefundedAmount(MoneyUtils.ZERO);
            ra.setCreatedBy(actorId);
            receiptAllocationMapper.insert(ra);

            BigDecimal newNetReceived = MoneyUtils.scale2(item.getNetReceivedAmount().add(allocAmt));
            item.setNetReceivedAmount(newNetReceived);

            if (order.getPartnerIdSnapshot() != null) {
                BigDecimal newCumAccrued = computeCumulativeAccrued(item, newNetReceived);
                BigDecimal delta = MoneyUtils.scale2(newCumAccrued.subtract(item.getCumulativeAccruedCommission()));
                item.setCumulativeAccruedCommission(newCumAccrued);

                if (MoneyUtils.isPositive(delta)) {
                    CommissionAccrual accrual = new CommissionAccrual();
                    accrual.setOrderItemId(item.getId());
                    accrual.setSourceType("RECEIPT");
                    accrual.setSourceId(receipt.getId());
                    accrual.setPartnerId(order.getPartnerIdSnapshot());
                    accrual.setSignedAmount(delta);
                    accrual.setEligibleAt(eligibleAt);
                    accrual.setSettled(false);
                    accrual.setCreatedBy(actorId);
                    accrualMapper.insert(accrual);

                    ledgerService.postAccrual(
                            order.getPartnerIdSnapshot(), "RECEIPT", receipt.getId(), accrual.getId(),
                            delta, "RECEIPT:" + receipt.getId() + ":ITEM:" + item.getId(),
                            "回款确认计佣 (" + receipt.getReceiptNo() + ")");
                }
            }
            itemMapper.updateById(item);
        }

        receipt.setAllocatedAmount(totalAllocated);
        receipt.setUnallocatedAmount(unallocated);
        receipt.setStatus("CONFIRMED");
        receipt.setConfirmedAt(now);
        receipt.setConfirmedBy(actorId);
        receiptMapper.updateById(receipt);

        BigDecimal newOrderReceived = MoneyUtils.scale2(order.getReceivedAmount().add(totalAllocated));
        order.setReceivedAmount(newOrderReceived);
        order.setReceiptStatus(newOrderReceived.compareTo(order.getGrossAmount()) >= 0 ? "PAID"
                : (MoneyUtils.isPositive(newOrderReceived) ? "PARTIAL" : "UNPAID"));
        orderMapper.updateById(order);

        // Compliant V1.2 incentives: strictly 1-level mentor fee (from company pool) + automatic rank upgrade
        if (order.getPartnerIdSnapshot() != null && MoneyUtils.isPositive(totalAllocated)) {
            incentiveService.postMentorServiceFeeOnReceipt(order.getPartnerIdSnapshot(), receipt.getId(), totalAllocated);
            incentiveService.evaluateAndUpgradeRank(order.getPartnerIdSnapshot());
        }

        auditService.record("RECEIPT_CONFIRM", "receipt", receiptId,
                Map.of("status", "DRAFT"),
                Map.of("status", "CONFIRMED", "allocated", totalAllocated, "unallocated", unallocated),
                "确认回款并触发计佣");
        return receipt;
    }

    @Transactional
    public Refund createRefund(Long originalReceiptId, BigDecimal amount, String reason, Long proofFileId) {
        if (!MoneyUtils.isPositive(amount)) throw BizException.badRequest("退款金额必须大于 0");
        if (reason == null || reason.isBlank()) throw BizException.badRequest("退款必须填写原因");
        Receipt receipt = receiptMapper.selectById(originalReceiptId);
        if (receipt == null || !"CONFIRMED".equals(receipt.getStatus())) {
            throw BizException.badRequest("原回款单不存在或未确认");
        }
        Refund refund = new Refund();
        refund.setRefundNo("RFD-" + System.currentTimeMillis() + "-" + (100 + new Random().nextInt(900)));
        refund.setOriginalReceiptId(originalReceiptId);
        refund.setAmount(MoneyUtils.scale2(amount));
        refund.setReason(reason);
        refund.setStatus("DRAFT");
        refund.setProofFileId(proofFileId);
        refund.setCreatedBy(SecurityUtils.currentUserId());
        refundMapper.insert(refund);
        return refund;
    }

    /**
     * Finance confirms refund:
     * - Allocates refund to original receipt_allocation rows (manual by orderItemId or proportional)
     * - Ensures refund never exceeds refundable received amount
     * - Recomputes cumulative accrued commission and posts negative reversal delta (FIN-05, FIN-06, FIN-07)
     */
    @Transactional
    public Refund confirmRefund(Long refundId, Map<Long, BigDecimal> manualByOrderItemId) {
        Refund refund = refundMapper.selectByIdForUpdate(refundId);
        if (refund == null) throw BizException.notFound("退款单不存在");
        if ("CONFIRMED".equals(refund.getStatus())) {
            return refund;
        }

        Receipt origReceipt = receiptMapper.selectByIdForUpdate(refund.getOriginalReceiptId());
        SalesOrder order = orderMapper.selectByIdForUpdate(origReceipt.getOrderId());
        List<ReceiptAllocation> origAllocs = receiptAllocationMapper.selectList(
                new LambdaQueryWrapper<ReceiptAllocation>()
                        .eq(ReceiptAllocation::getReceiptId, origReceipt.getId())
                        .orderByAsc(ReceiptAllocation::getId));

        BigDecimal totalRefundable = origAllocs.stream()
                .map(a -> MoneyUtils.scale2(a.getAmount().subtract(a.getRefundedAmount())))
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
        if (refund.getAmount().compareTo(totalRefundable) > 0) {
            throw BizException.badRequest("退款金额超出原回款可退余额: " + totalRefundable);
        }

        Map<Long, BigDecimal> refundAllocByOrigAllocId = new LinkedHashMap<>();
        if (manualByOrderItemId != null && !manualByOrderItemId.isEmpty()) {
            BigDecimal sum = MoneyUtils.ZERO;
            for (ReceiptAllocation oa : origAllocs) {
                BigDecimal req = manualByOrderItemId.get(oa.getOrderItemId());
                if (req != null && MoneyUtils.isPositive(req)) {
                    BigDecimal rem = MoneyUtils.scale2(oa.getAmount().subtract(oa.getRefundedAmount()));
                    if (req.compareTo(rem) > 0) {
                        throw BizException.badRequest("订单行退款额超出可退实收: " + oa.getOrderItemId());
                    }
                    refundAllocByOrigAllocId.put(oa.getId(), MoneyUtils.scale2(req));
                    sum = MoneyUtils.scale2(sum.add(req));
                }
            }
            if (sum.compareTo(refund.getAmount()) != 0) {
                throw BizException.badRequest("指定退款分配合计必须等于退款总额");
            }
        } else {
            // Proportional allocation across refundable original allocations
            List<ReceiptAllocation> active = origAllocs.stream()
                    .filter(a -> a.getAmount().subtract(a.getRefundedAmount()).compareTo(BigDecimal.ZERO) > 0)
                    .toList();
            BigDecimal remaining = refund.getAmount();
            for (int i = 0; i < active.size(); i++) {
                ReceiptAllocation oa = active.get(i);
                BigDecimal avail = MoneyUtils.scale2(oa.getAmount().subtract(oa.getRefundedAmount()));
                BigDecimal share = (i == active.size() - 1)
                        ? MoneyUtils.min(remaining, avail)
                        : MoneyUtils.min(avail, refund.getAmount().multiply(avail).divide(totalRefundable, 2, RoundingMode.HALF_UP));
                if (MoneyUtils.isPositive(share)) {
                    refundAllocByOrigAllocId.put(oa.getId(), share);
                    remaining = MoneyUtils.scale2(remaining.subtract(share));
                }
            }
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Long actorId = SecurityUtils.currentUserId();

        for (ReceiptAllocation oa : origAllocs) {
            BigDecimal rAmt = refundAllocByOrigAllocId.get(oa.getId());
            if (rAmt == null || !MoneyUtils.isPositive(rAmt)) continue;

            oa.setRefundedAmount(MoneyUtils.scale2(oa.getRefundedAmount().add(rAmt)));
            receiptAllocationMapper.updateById(oa);

            RefundAllocation rfa = new RefundAllocation();
            rfa.setRefundId(refund.getId());
            rfa.setOriginalAllocationId(oa.getId());
            rfa.setAmount(rAmt);
            rfa.setCreatedBy(actorId);
            refundAllocationMapper.insert(rfa);

            SalesOrderItem item = itemMapper.selectById(oa.getOrderItemId());
            BigDecimal newNetReceived = MoneyUtils.scale2(item.getNetReceivedAmount().subtract(rAmt));
            item.setNetReceivedAmount(newNetReceived);

            if (order.getPartnerIdSnapshot() != null) {
                BigDecimal newCumAccrued = computeCumulativeAccrued(item, newNetReceived);
                BigDecimal delta = MoneyUtils.scale2(newCumAccrued.subtract(item.getCumulativeAccruedCommission()));
                item.setCumulativeAccruedCommission(newCumAccrued);

                if (MoneyUtils.isNegative(delta)) {
                    CommissionAccrual accrual = new CommissionAccrual();
                    accrual.setOrderItemId(item.getId());
                    accrual.setSourceType("REFUND");
                    accrual.setSourceId(refund.getId());
                    accrual.setPartnerId(order.getPartnerIdSnapshot());
                    accrual.setSignedAmount(delta);
                    accrual.setEligibleAt(now);
                    accrual.setSettled(true);
                    accrual.setCreatedBy(actorId);
                    accrualMapper.insert(accrual);

                    ledgerService.postAccrual(
                            order.getPartnerIdSnapshot(), "REFUND", refund.getId(), accrual.getId(),
                            delta, "REFUND:" + refund.getId() + ":ITEM:" + item.getId(),
                            "退款冲减佣金 (" + refund.getRefundNo() + ")");
                }
            }
            itemMapper.updateById(item);
        }

        order.setReceivedAmount(MoneyUtils.scale2(order.getReceivedAmount().subtract(refund.getAmount())));
        order.setReceiptStatus(order.getReceivedAmount().compareTo(order.getGrossAmount()) >= 0 ? "PAID"
                : (MoneyUtils.isPositive(order.getReceivedAmount()) ? "PARTIAL" : "UNPAID"));
        orderMapper.updateById(order);

        refund.setStatus("CONFIRMED");
        refund.setConfirmedAt(now);
        refund.setConfirmedBy(actorId);
        refundMapper.updateById(refund);

        auditService.record("REFUND_CONFIRM", "refund", refundId,
                Map.of("status", "DRAFT"), Map.of("status", "CONFIRMED", "amount", refund.getAmount()), refund.getReason());
        return refund;
    }

    private Map<Long, BigDecimal> computeAllocations(BigDecimal receiptAmount, List<SalesOrderItem> items,
                                                     Map<Long, BigDecimal> manual) {
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        if (manual != null && !manual.isEmpty()) {
            BigDecimal sum = MoneyUtils.ZERO;
            for (SalesOrderItem it : items) {
                BigDecimal req = manual.get(it.getId());
                if (req != null && MoneyUtils.isPositive(req)) {
                    BigDecimal rem = MoneyUtils.scale2(it.getGrossAmount().subtract(it.getNetReceivedAmount()));
                    if (req.compareTo(rem) > 0) {
                        throw BizException.badRequest("分配金额超过订单行剩余应收: " + it.getId());
                    }
                    result.put(it.getId(), MoneyUtils.scale2(req));
                    sum = MoneyUtils.scale2(sum.add(req));
                }
            }
            if (sum.compareTo(receiptAmount) > 0) {
                throw BizException.badRequest("分配合计不能大于回款金额");
            }
            return result;
        }

        List<SalesOrderItem> openItems = items.stream()
                .filter(it -> it.getGrossAmount().subtract(it.getNetReceivedAmount()).compareTo(BigDecimal.ZERO) > 0)
                .toList();
        BigDecimal totalRemaining = openItems.stream()
                .map(it -> MoneyUtils.scale2(it.getGrossAmount().subtract(it.getNetReceivedAmount())))
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
        if (!MoneyUtils.isPositive(totalRemaining)) {
            return result;
        }

        BigDecimal toAllocate = MoneyUtils.min(receiptAmount, totalRemaining);
        BigDecimal left = toAllocate;
        for (int i = 0; i < openItems.size(); i++) {
            SalesOrderItem it = openItems.get(i);
            BigDecimal itemRem = MoneyUtils.scale2(it.getGrossAmount().subtract(it.getNetReceivedAmount()));
            BigDecimal share;
            if (i == openItems.size() - 1) {
                // Remainder penny goes to last open line item
                share = MoneyUtils.min(left, itemRem);
            } else {
                share = toAllocate.multiply(itemRem).divide(totalRemaining, 2, RoundingMode.HALF_UP);
                share = MoneyUtils.min(share, MoneyUtils.min(left, itemRem));
            }
            if (MoneyUtils.isPositive(share)) {
                result.put(it.getId(), share);
                left = MoneyUtils.scale2(left.subtract(share));
            }
        }
        return result;
    }

    private BigDecimal computeCumulativeAccrued(SalesOrderItem item, BigDecimal netReceived) {
        if (!MoneyUtils.isPositive(netReceived) || !MoneyUtils.isPositive(item.getGrossAmount())) {
            return MoneyUtils.ZERO;
        }
        BigDecimal eligibleBase;
        if ("TAX_EXCLUDED".equals(item.getBasisTypeSnapshot())) {
            eligibleBase = netReceived.multiply(item.getCommissionBase())
                    .divide(item.getGrossAmount(), 2, RoundingMode.HALF_UP);
        } else {
            eligibleBase = netReceived;
        }
        eligibleBase = MoneyUtils.min(eligibleBase, item.getCommissionBase());
        BigDecimal accrued = MoneyUtils.multiplyMoney(eligibleBase, item.getRateSnapshot());
        return MoneyUtils.min(accrued, item.getExpectedCommission());
    }

    private int getUnlockDelayDays() {
        SettlementPolicy policy = policyMapper.selectOne(
                new LambdaQueryWrapper<SettlementPolicy>().eq(SettlementPolicy::getStatus, "ACTIVE").last("LIMIT 1"));
        return policy != null && policy.getUnlockDelayDays() != null ? policy.getUnlockDelayDays() : 0;
    }

    public List<Receipt> listReceipts() {
        return receiptMapper.selectList(new LambdaQueryWrapper<Receipt>().orderByDesc(Receipt::getCreatedAt));
    }

    public List<Refund> listRefunds() {
        return refundMapper.selectList(new LambdaQueryWrapper<Refund>().orderByDesc(Refund::getCreatedAt));
    }
}

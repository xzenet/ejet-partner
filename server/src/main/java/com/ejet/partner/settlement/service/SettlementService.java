package com.ejet.partner.settlement.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.ledger.entity.CommissionAccrual;
import com.ejet.partner.ledger.mapper.CommissionAccrualMapper;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.settlement.entity.SettlementBatch;
import com.ejet.partner.settlement.entity.SettlementDetail;
import com.ejet.partner.settlement.entity.SettlementPolicy;
import com.ejet.partner.settlement.mapper.SettlementBatchMapper;
import com.ejet.partner.settlement.mapper.SettlementDetailMapper;
import com.ejet.partner.settlement.mapper.SettlementPolicyMapper;
import com.ejet.partner.system.service.AuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SettlementService {
    private final SettlementPolicyMapper policyMapper;
    private final SettlementBatchMapper batchMapper;
    private final SettlementDetailMapper detailMapper;
    private final CommissionAccrualMapper accrualMapper;
    private final LedgerService ledgerService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public SettlementPolicy getActivePolicy() {
        SettlementPolicy p = policyMapper.selectOne(
                new LambdaQueryWrapper<SettlementPolicy>().eq(SettlementPolicy::getStatus, "ACTIVE").last("LIMIT 1"));
        if (p == null) {
            throw BizException.notFound("未配置生效的结算与提现政策");
        }
        return p;
    }

    @Transactional
    public SettlementPolicy updatePolicy(SettlementPolicy req) {
        SettlementPolicy p = getActivePolicy();
        if (req.getName() != null) p.setName(req.getName());
        if (req.getTimezone() != null) {
            ZoneId.of(req.getTimezone()); // validate
            p.setTimezone(req.getTimezone());
        }
        if (req.getCutoffDay() != null) p.setCutoffDay(req.getCutoffDay());
        if (req.getUnlockDelayDays() != null) p.setUnlockDelayDays(req.getUnlockDelayDays());
        if (req.getWindowStartDay() != null) p.setWindowStartDay(req.getWindowStartDay());
        if (req.getWindowEndDay() != null) p.setWindowEndDay(req.getWindowEndDay());
        if (req.getMinAmount() != null) p.setMinAmount(MoneyUtils.scale2(req.getMinAmount()));
        if (req.getMaxAmount() != null) p.setMaxAmount(MoneyUtils.scale2(req.getMaxAmount()));
        if (req.getRequireDualReview() != null) p.setRequireDualReview(req.getRequireDualReview());
        policyMapper.updateById(p);
        auditService.record("POLICY_UPDATE", "settlement_policy", p.getId(), null, p, "更新结算提现政策");
        return p;
    }

    /**
     * Checks whether the withdrawal window [start, end) is open at `instant` in the configured timezone.
     * Supports cross-month ranges (e.g. start=28, end=5) and half-open [startDay 00:00, endDay+1 00:00) semantics (SET-03).
     */
    public boolean isWithdrawalWindowOpen(SettlementPolicy policy, Instant instant) {
        ZoneId zone = ZoneId.of(policy.getTimezone() == null ? "Asia/Shanghai" : policy.getTimezone());
        ZonedDateTime zdt = instant.atZone(zone);
        int dom = zdt.getDayOfMonth();
        int start = policy.getWindowStartDay();
        int end = policy.getWindowEndDay();
        if (start <= end) {
            return dom >= start && dom <= end;
        } else {
            // Cross-month window: e.g. 28th to 5th
            return dom >= start || dom <= end;
        }
    }

    public Map<String, Object> getWindowStatus(Instant instant) {
        SettlementPolicy p = getActivePolicy();
        ZoneId zone = ZoneId.of(p.getTimezone() == null ? "Asia/Shanghai" : p.getTimezone());
        ZonedDateTime nowZoned = instant.atZone(zone);
        boolean open = isWithdrawalWindowOpen(p, instant);
        LocalDate nextStart;
        if (nowZoned.getDayOfMonth() <= p.getWindowStartDay()) {
            nextStart = nowZoned.toLocalDate().withDayOfMonth(Math.min(p.getWindowStartDay(), nowZoned.toLocalDate().lengthOfMonth()));
        } else {
            LocalDate nextMonth = nowZoned.toLocalDate().plusMonths(1);
            nextStart = nextMonth.withDayOfMonth(Math.min(p.getWindowStartDay(), nextMonth.lengthOfMonth()));
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("policyName", p.getName());
        m.put("timezone", p.getTimezone());
        m.put("windowStartDay", p.getWindowStartDay());
        m.put("windowEndDay", p.getWindowEndDay());
        m.put("minAmount", p.getMinAmount());
        m.put("maxAmount", p.getMaxAmount());
        m.put("unlockDelayDays", p.getUnlockDelayDays());
        m.put("requireDualReview", p.getRequireDualReview());
        m.put("isOpenNow", open);
        m.put("nextWindowStart", nextStart.toString());
        return m;
    }

    /**
     * Generates a PREVIEW settlement batch for eligible unsettled positive accruals.
     * Protected by UNIQUE(accrual_id) on settlement_detail so duplicate/parallel runs never double-settle (SET-01, SET-02).
     */
    @Transactional
    public SettlementBatch previewBatch(LocalDateTime periodStart, LocalDateTime periodEnd, LocalDateTime asOfUtc) {
        SettlementPolicy policy = getActivePolicy();
        LocalDateTime effectiveAsOf = asOfUtc != null ? asOfUtc : LocalDateTime.now(ZoneOffset.UTC);

        List<CommissionAccrual> candidates = accrualMapper.selectList(
                new LambdaQueryWrapper<CommissionAccrual>()
                        .eq(CommissionAccrual::getSettled, false)
                        .gt(CommissionAccrual::getSignedAmount, BigDecimal.ZERO)
                        .le(CommissionAccrual::getEligibleAt, effectiveAsOf)
                        .ge(periodStart != null, CommissionAccrual::getCreatedAt, periodStart)
                        .lt(periodEnd != null, CommissionAccrual::getCreatedAt, periodEnd)
                        .orderByAsc(CommissionAccrual::getId));

        if (candidates.isEmpty()) {
            throw BizException.badRequest("当前区间内没有已过等待期的待结算计提记录");
        }

        Long actorId = null;
        try { actorId = SecurityUtils.currentUserId(); } catch (Exception ignored) {}

        SettlementBatch batch = new SettlementBatch();
        batch.setBatchNo("SET-" + System.currentTimeMillis() + "-" + (100 + new Random().nextInt(900)));
        batch.setPeriodStart(periodStart != null ? periodStart : effectiveAsOf.minusMonths(1));
        batch.setPeriodEnd(periodEnd != null ? periodEnd : effectiveAsOf);
        try {
            batch.setPolicySnapshot(objectMapper.writeValueAsString(policy));
        } catch (Exception e) {
            batch.setPolicySnapshot("{}");
        }
        batch.setTotalAmount(MoneyUtils.ZERO);
        batch.setStatus("PREVIEW");
        batch.setCreatedBy(actorId);
        batchMapper.insert(batch);

        BigDecimal total = MoneyUtils.ZERO;
        int inserted = 0;
        for (CommissionAccrual acc : candidates) {
            // Skip if already claimed by another batch (DB UNIQUE constraint guarantees atomicity)
            Long existing = detailMapper.selectCount(
                    new LambdaQueryWrapper<SettlementDetail>().eq(SettlementDetail::getAccrualId, acc.getId()));
            if (existing != null && existing > 0) continue;

            SettlementDetail detail = new SettlementDetail();
            detail.setBatchId(batch.getId());
            detail.setAccrualId(acc.getId());
            detail.setPartnerId(acc.getPartnerId());
            detail.setSettledAmount(acc.getSignedAmount());
            detail.setCreatedBy(actorId);
            try {
                detailMapper.insert(detail);
                total = MoneyUtils.scale2(total.add(acc.getSignedAmount()));
                inserted++;
            } catch (DuplicateKeyException ignored) {
                // Parallel batch already claimed this accrual (SET-02)
            }
        }

        if (inserted == 0) {
            throw BizException.conflict("所有符合条件的计提均已被其他结算批次占用");
        }

        batch.setTotalAmount(total);
        batchMapper.updateById(batch);

        auditService.record("SETTLEMENT_PREVIEW", "settlement_batch", batch.getId(), null,
                Map.of("batchNo", batch.getBatchNo(), "totalAmount", total, "count", inserted), "生成结算预览批次");
        return batch;
    }

    /**
     * Finance approves settlement batch: releases PENDING -> AVAILABLE (auto-offsetting RECOVERY).
     */
    @Transactional
    public SettlementBatch approveBatch(Long batchId) {
        SettlementBatch batch = batchMapper.selectByIdForUpdate(batchId);
        if (batch == null) throw BizException.notFound("结算批次不存在");
        if ("APPROVED".equals(batch.getStatus())) {
            return batch;
        }

        List<SettlementDetail> details = detailMapper.selectList(
                new LambdaQueryWrapper<SettlementDetail>()
                        .eq(SettlementDetail::getBatchId, batchId)
                        .orderByAsc(SettlementDetail::getPartnerId));

        // Aggregate per partner in ascending partner_id order (consistent lock ordering)
        Map<Long, BigDecimal> byPartner = new TreeMap<>();
        for (SettlementDetail d : details) {
            byPartner.merge(d.getPartnerId(), d.getSettledAmount(), (a, b) -> MoneyUtils.scale2(a.add(b)));
            CommissionAccrual acc = accrualMapper.selectById(d.getAccrualId());
            if (acc != null) {
                acc.setSettled(true);
                accrualMapper.updateById(acc);
            }
        }

        for (Map.Entry<Long, BigDecimal> entry : byPartner.entrySet()) {
            ledgerService.postSettlement(
                    entry.getKey(), batchId, entry.getValue(),
                    "SETTLEMENT:" + batchId + ":PARTNER:" + entry.getKey(),
                    "月度结算释放 (" + batch.getBatchNo() + ")");
        }

        batch.setStatus("APPROVED");
        batch.setApprovedBy(SecurityUtils.currentUserId());
        batch.setApprovedAt(LocalDateTime.now(ZoneOffset.UTC));
        batchMapper.updateById(batch);

        auditService.record("SETTLEMENT_APPROVE", "settlement_batch", batchId,
                Map.of("status", "PREVIEW"), Map.of("status", "APPROVED", "totalAmount", batch.getTotalAmount()),
                "财务确认结算批次");
        return batch;
    }

    public List<SettlementBatch> listBatches() {
        return batchMapper.selectList(new LambdaQueryWrapper<SettlementBatch>().orderByDesc(SettlementBatch::getCreatedAt));
    }

    public List<Map<String, Object>> listPartnerSettlements(Long partnerId) {
        List<SettlementDetail> details = detailMapper.selectList(
                new LambdaQueryWrapper<SettlementDetail>()
                        .eq(SettlementDetail::getPartnerId, partnerId)
                        .orderByDesc(SettlementDetail::getId));
        Map<Long, BigDecimal> batchTotals = new LinkedHashMap<>();
        for (SettlementDetail d : details) {
            batchTotals.merge(d.getBatchId(), d.getSettledAmount(), (a, b) -> MoneyUtils.scale2(a.add(b)));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : batchTotals.entrySet()) {
            SettlementBatch b = batchMapper.selectById(e.getKey());
            if (b != null) {
                out.add(Map.of(
                        "batchId", b.getId(),
                        "batchNo", b.getBatchNo(),
                        "periodStart", b.getPeriodStart(),
                        "periodEnd", b.getPeriodEnd(),
                        "status", b.getStatus(),
                        "partnerSettledAmount", e.getValue(),
                        "approvedAt", b.getApprovedAt() != null ? b.getApprovedAt().toString() : ""
                ));
            }
        }
        return out;
    }
}

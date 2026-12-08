package com.ejet.partner.partner.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.mapper.CustomerAssignmentCurrentMapper;
import com.ejet.partner.finance.entity.Receipt;
import com.ejet.partner.finance.mapper.ReceiptMapper;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerRankConfig;
import com.ejet.partner.partner.entity.TierBonusRule;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.partner.mapper.PartnerRankConfigMapper;
import com.ejet.partner.partner.mapper.TierBonusRuleMapper;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.mapper.SalesOrderMapper;
import com.ejet.partner.system.entity.SystemConfig;
import com.ejet.partner.system.mapper.SystemConfigMapper;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.*;

/**
 * Compliant High-Incentive Engine (V1.2):
 * 1) Partner Rank & Privileges based purely on real received sales (no headcount pyramid).
 * 2) Monthly Tier Sprint Bonus (TIER_BONUS) posted to append-only double-entry ledger.
 * 3) Strictly 1-Level Direct Mentor Service Fee (MENTOR_SERVICE_FEE):
 *    - Maximum 1 direct hop ONLY (never recurses to level 2/3).
 *    - Funded strictly from company SOURCE pool (never deducts from mentee's commission).
 */
@Service
@RequiredArgsConstructor
public class IncentiveService {
    private final PartnerMapper partnerMapper;
    private final PartnerRankConfigMapper rankConfigMapper;
    private final TierBonusRuleMapper tierBonusRuleMapper;
    private final SalesOrderMapper orderMapper;
    private final ReceiptMapper receiptMapper;
    private final CustomerAssignmentCurrentMapper assignmentCurrentMapper;
    private final SystemConfigMapper configMapper;
    private final LedgerService ledgerService;
    private final AuditService auditService;

    public List<PartnerRankConfig> listRanks() {
        return rankConfigMapper.selectList(new LambdaQueryWrapper<PartnerRankConfig>()
                .orderByAsc(PartnerRankConfig::getSortOrder)
                .orderByAsc(PartnerRankConfig::getMinReceivedSales));
    }

    @Transactional
    public PartnerRankConfig saveRankConfig(PartnerRankConfig req) {
        if (req.getRankCode() == null || req.getRankCode().isBlank() || req.getRankName() == null || req.getRankName().isBlank()) {
            throw BizException.badRequest("级别编码与级别名称不能为空");
        }
        String code = req.getRankCode().trim().toUpperCase();
        PartnerRankConfig existing = rankConfigMapper.selectById(code);
        if (existing == null) {
            PartnerRankConfig c = new PartnerRankConfig();
            c.setRankCode(code);
            c.setRankName(req.getRankName().trim());
            c.setMinReceivedSales(req.getMinReceivedSales() != null ? req.getMinReceivedSales() : BigDecimal.ZERO);
            c.setMaxActiveClaims(req.getMaxActiveClaims() != null ? req.getMaxActiveClaims() : 15);
            c.setLeadProtectDays(req.getLeadProtectDays() != null ? req.getLeadProtectDays() : 30);
            c.setOppProtectDays(req.getOppProtectDays() != null ? req.getOppProtectDays() : 180);
            c.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 10);
            rankConfigMapper.insert(c);
            return c;
        }
        existing.setRankName(req.getRankName().trim());
        if (req.getMinReceivedSales() != null) existing.setMinReceivedSales(req.getMinReceivedSales());
        if (req.getMaxActiveClaims() != null) existing.setMaxActiveClaims(req.getMaxActiveClaims());
        if (req.getLeadProtectDays() != null) existing.setLeadProtectDays(req.getLeadProtectDays());
        if (req.getOppProtectDays() != null) existing.setOppProtectDays(req.getOppProtectDays());
        if (req.getSortOrder() != null) existing.setSortOrder(req.getSortOrder());
        rankConfigMapper.updateById(existing);
        return existing;
    }

    public List<TierBonusRule> listTierRules() {
        return tierBonusRuleMapper.selectList(new LambdaQueryWrapper<TierBonusRule>()
                .eq(TierBonusRule::getStatus, "ACTIVE")
                .orderByAsc(TierBonusRule::getMinMonthlySales));
    }

    @Transactional
    public Partner bindReferrer(Long partnerId, Long referrerPartnerId, Integer validMonths) {
        if (partnerId.equals(referrerPartnerId)) {
            throw BizException.badRequest("禁止绑定本人为推荐人");
        }
        Partner mentee = partnerMapper.selectById(partnerId);
        Partner referrer = partnerMapper.selectById(referrerPartnerId);
        if (mentee == null || referrer == null) {
            throw BizException.notFound("渠道伙伴不存在");
        }
        if (partnerId.equals(referrer.getReferrerPartnerId())) {
            throw BizException.conflict("禁止循环推荐绑定");
        }
        int months = (validMonths != null && validMonths > 0 && validMonths <= 36)
                ? validMonths : getDefaultMentorMonths();
        mentee.setReferrerPartnerId(referrerPartnerId);
        mentee.setMentorValidUntil(LocalDateTime.now(ZoneOffset.UTC).plusMonths(months));
        partnerMapper.updateById(mentee);

        auditService.record("PARTNER_BIND_REFERRER", "partner", partnerId, null,
                Map.of("referrerPartnerId", referrerPartnerId, "validMonths", months),
                "绑定合规一级引荐培育关系");
        return mentee;
    }

    /**
     * Strictly 1-hop direct mentor service fee triggered on real customer receipt confirmation.
     * Never recurses to grand-referrer; never deducts from mentee's own commission.
     */
    @Transactional
    public BigDecimal postMentorServiceFeeOnReceipt(Long menteePartnerId, Long receiptId, BigDecimal allocatedAmount) {
        if (menteePartnerId == null || !MoneyUtils.isPositive(allocatedAmount)) {
            return MoneyUtils.ZERO;
        }
        Partner mentee = partnerMapper.selectById(menteePartnerId);
        if (mentee == null || mentee.getReferrerPartnerId() == null) {
            return MoneyUtils.ZERO;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (mentee.getMentorValidUntil() != null && now.isAfter(mentee.getMentorValidUntil())) {
            return MoneyUtils.ZERO;
        }
        Partner referrer = partnerMapper.selectById(mentee.getReferrerPartnerId());
        if (referrer == null || !"ACTIVE".equals(referrer.getStatus())) {
            return MoneyUtils.ZERO;
        }

        BigDecimal rate = getMentorFeeRate();
        BigDecimal fee = MoneyUtils.multiplyMoney(allocatedAmount, rate);
        if (!MoneyUtils.isPositive(fee)) {
            return MoneyUtils.ZERO;
        }

        ledgerService.postAccrual(
                referrer.getId(), "MENTOR_SERVICE_FEE", receiptId, null,
                fee, "MENTOR_FEE:RCP:" + receiptId,
                "合规一级培育服务费（独立利润池拨付，不扣新人佣金，回款ID:" + receiptId + "）");
        return fee;
    }

    /**
     * Evaluates and upgrades partner rank based on cumulative real received sales.
     */
    @Transactional
    public PartnerRankConfig evaluateAndUpgradeRank(Long partnerId) {
        Partner partner = partnerMapper.selectById(partnerId);
        if (partner == null) return null;

        BigDecimal cumulativeReceived = getCumulativeReceivedSales(partnerId);
        List<PartnerRankConfig> ranks = listRanks();
        PartnerRankConfig best = ranks.get(0);
        for (PartnerRankConfig r : ranks) {
            if (cumulativeReceived.compareTo(r.getMinReceivedSales()) >= 0) {
                best = r;
            }
        }
        if (!best.getRankCode().equals(partner.getRankCode())) {
            String before = partner.getRankCode();
            partner.setRankCode(best.getRankCode());
            partnerMapper.updateById(partner);
            auditService.record("PARTNER_RANK_UPGRADE", "partner", partnerId,
                    Map.of("rankCode", String.valueOf(before)),
                    Map.of("rankCode", best.getRankCode(), "cumulativeReceivedSales", cumulativeReceived),
                    "累计回款达标自动晋升合伙人职级");
        }
        return best;
    }

    /**
     * Runs monthly tier sprint bonus (TIER_BONUS) idempotently for a given YYYY-MM period.
     */
    @Transactional
    public Map<String, Object> runMonthlyTierBonus(String yearMonth) {
        YearMonth ym = (yearMonth != null && yearMonth.matches("\\d{4}-\\d{2}"))
                ? YearMonth.parse(yearMonth) : YearMonth.now(ZoneOffset.UTC);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();

        List<TierBonusRule> rules = listTierRules();
        List<Partner> partners = partnerMapper.selectList(
                new LambdaQueryWrapper<Partner>().eq(Partner::getStatus, "ACTIVE"));

        List<Map<String, Object>> awarded = new ArrayList<>();
        for (Partner p : partners) {
            BigDecimal monthlySales = getMonthlyReceivedSales(p.getId(), start, end);
            TierBonusRule matched = matchTierRule(rules, monthlySales);
            if (matched == null) continue;

            BigDecimal bonus = MoneyUtils.multiplyMoney(monthlySales, matched.getBonusRate());
            if (!MoneyUtils.isPositive(bonus)) continue;

            ledgerService.postAccrual(
                    p.getId(), "TIER_BONUS", matched.getId(), null,
                    bonus, "TIER_BONUS:" + ym + ":PARTNER:" + p.getId(),
                    "月度阶梯冲刺补差奖金 (" + ym + " · " + matched.getName() + ")");

            awarded.add(Map.of(
                    "partnerId", p.getId(),
                    "displayName", p.getDisplayName(),
                    "monthlyReceivedSales", monthlySales,
                    "tierName", matched.getName(),
                    "bonusAmount", bonus
            ));
        }

        auditService.record("TIER_BONUS_RUN", "tier_bonus", ym.toString(), null,
                Map.of("period", ym.toString(), "awardedCount", awarded.size()), "执行月度阶梯冲刺奖结算");
        return Map.of("period", ym.toString(), "awarded", awarded);
    }

    public Map<String, Object> getPartnerIncentiveProfile(Long partnerId) {
        PartnerRankConfig currentRank = evaluateAndUpgradeRank(partnerId);
        List<PartnerRankConfig> allRanks = listRanks();
        PartnerRankConfig nextRank = null;
        for (PartnerRankConfig r : allRanks) {
            if (currentRank != null && r.getSortOrder() > currentRank.getSortOrder()) {
                nextRank = r;
                break;
            }
        }
        BigDecimal cumReceived = getCumulativeReceivedSales(partnerId);
        YearMonth ym = YearMonth.now(ZoneOffset.UTC);
        BigDecimal monthReceived = getMonthlyReceivedSales(partnerId, ym.atDay(1).atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay());

        int progressPct = 100;
        if (nextRank != null && MoneyUtils.isPositive(nextRank.getMinReceivedSales())) {
            progressPct = cumReceived.multiply(BigDecimal.valueOf(100))
                    .divide(nextRank.getMinReceivedSales(), 0, RoundingMode.DOWN)
                    .min(BigDecimal.valueOf(100)).intValue();
        }

        Long activeCustomers = assignmentCurrentMapper.selectCount(
                new LambdaQueryWrapper<CustomerAssignmentCurrent>().eq(CustomerAssignmentCurrent::getPartnerId, partnerId));
        Long directMentees = partnerMapper.selectCount(
                new LambdaQueryWrapper<Partner>().eq(Partner::getReferrerPartnerId, partnerId));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("currentRank", currentRank);
        out.put("nextRank", nextRank);
        out.put("cumulativeReceivedSales", cumReceived);
        out.put("monthlyReceivedSales", monthReceived);
        out.put("rankProgressPercent", progressPct);
        out.put("activeCustomerCount", activeCustomers == null ? 0 : activeCustomers);
        out.put("directMenteeCount", directMentees == null ? 0 : directMentees);
        out.put("mentorFeeRate", getMentorFeeRate());
        out.put("tierRules", listTierRules());
        out.put("allRanks", allRanks);
        return out;
    }

    private BigDecimal getCumulativeReceivedSales(Long partnerId) {
        List<SalesOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<SalesOrder>()
                .eq(SalesOrder::getPartnerIdSnapshot, partnerId)
                .ne(SalesOrder::getStatus, "DRAFT"));
        return orders.stream()
                .map(o -> o.getReceivedAmount() == null ? MoneyUtils.ZERO : o.getReceivedAmount())
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
    }

    private BigDecimal getMonthlyReceivedSales(Long partnerId, LocalDateTime start, LocalDateTime end) {
        List<SalesOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<SalesOrder>()
                .eq(SalesOrder::getPartnerIdSnapshot, partnerId)
                .ne(SalesOrder::getStatus, "DRAFT"));
        if (orders.isEmpty()) return MoneyUtils.ZERO;
        List<Long> orderIds = orders.stream().map(SalesOrder::getId).toList();
        List<Receipt> receipts = receiptMapper.selectList(new LambdaQueryWrapper<Receipt>()
                .in(Receipt::getOrderId, orderIds)
                .eq(Receipt::getStatus, "CONFIRMED")
                .ge(Receipt::getConfirmedAt, start)
                .lt(Receipt::getConfirmedAt, end));
        return receipts.stream()
                .map(r -> r.getAllocatedAmount() == null ? MoneyUtils.ZERO : r.getAllocatedAmount())
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
    }

    private TierBonusRule matchTierRule(List<TierBonusRule> rules, BigDecimal sales) {
        TierBonusRule best = null;
        for (TierBonusRule r : rules) {
            boolean geMin = sales.compareTo(r.getMinMonthlySales()) >= 0;
            boolean ltMax = r.getMaxMonthlySales() == null || sales.compareTo(r.getMaxMonthlySales()) < 0;
            if (geMin && ltMax) {
                best = r;
            }
        }
        return best;
    }

    private BigDecimal getMentorFeeRate() {
        SystemConfig cfg = configMapper.selectById("incentive.mentor_fee_rate");
        return cfg != null ? new BigDecimal(cfg.getConfigValue()) : new BigDecimal("0.015000");
    }

    private int getDefaultMentorMonths() {
        SystemConfig cfg = configMapper.selectById("incentive.mentor_valid_months");
        return cfg != null ? Integer.parseInt(cfg.getConfigValue()) : 12;
    }
}

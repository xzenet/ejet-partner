package com.ejet.partner.sales.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.mapper.CommissionRuleVersionMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.SystemConfig;
import com.ejet.partner.system.mapper.SystemConfigMapper;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CommissionRuleService {
    private static final List<String> SCOPE_PRIORITY = List.of(
            "PARTNER_PRODUCT",
            "PARTNER_CATEGORY",
            "PARTNER_DEFAULT",
            "CATEGORY_DEFAULT",
            "PLATFORM_DEFAULT"
    );

    private final CommissionRuleVersionMapper ruleMapper;
    private final SystemConfigMapper configMapper;
    private final AuditService auditService;

    public List<CommissionRuleVersion> listAll() {
        return ruleMapper.selectList(new LambdaQueryWrapper<CommissionRuleVersion>()
                .orderByDesc(CommissionRuleVersion::getId));
    }

    @Transactional
    public CommissionRuleVersion createRule(CommissionRuleVersion rule) {
        validateRate(rule.getRate());
        if (rule.getRuleId() == null || rule.getRuleId().isBlank()) {
            rule.setRuleId("RULE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        }
        if (rule.getVersion() == null) rule.setVersion(1);
        if (rule.getBasisType() == null) rule.setBasisType("TAX_INCLUDED");
        if (rule.getCalcMode() == null) rule.setCalcMode("FIXED_RATE");
        if (rule.getMinMarginRate() == null) rule.setMinMarginRate(BigDecimal.ZERO);
        if (rule.getBelowLineFactor() == null) rule.setBelowLineFactor(BigDecimal.ONE);
        if (rule.getValidFrom() == null) rule.setValidFrom(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        rule.setRate(MoneyUtils.scale6(rule.getRate()));
        rule.setStatus("DRAFT");
        rule.setCreatedBy(SecurityUtils.currentUserId());
        ruleMapper.insert(rule);

        auditService.record("RULE_CREATE", "commission_rule_version", rule.getId(), null,
                Map.of("scope", rule.getScope(), "rate", rule.getRate(), "basisType", rule.getBasisType()), "新建佣金规则");
        return rule;
    }

    @Transactional
    public CommissionRuleVersion publishRule(Long id) {
        CommissionRuleVersion rule = ruleMapper.selectById(id);
        if (rule == null) throw BizException.notFound("佣金规则不存在");
        validateRate(rule.getRate());

        // Check overlapping PUBLISHED rule in the same scope & target keys
        LambdaQueryWrapper<CommissionRuleVersion> qw = new LambdaQueryWrapper<CommissionRuleVersion>()
                .eq(CommissionRuleVersion::getScope, rule.getScope())
                .eq(CommissionRuleVersion::getStatus, "PUBLISHED")
                .ne(CommissionRuleVersion::getId, id);
        if (rule.getPartnerId() != null) qw.eq(CommissionRuleVersion::getPartnerId, rule.getPartnerId());
        else qw.isNull(CommissionRuleVersion::getPartnerId);
        if (rule.getCategoryId() != null) qw.eq(CommissionRuleVersion::getCategoryId, rule.getCategoryId());
        else qw.isNull(CommissionRuleVersion::getCategoryId);
        if (rule.getProductId() != null) qw.eq(CommissionRuleVersion::getProductId, rule.getProductId());
        else qw.isNull(CommissionRuleVersion::getProductId);

        List<CommissionRuleVersion> peers = ruleMapper.selectList(qw);
        for (CommissionRuleVersion peer : peers) {
            if (isOverlapping(rule.getValidFrom(), rule.getValidTo(), peer.getValidFrom(), peer.getValidTo())) {
                // Retire previous version cleanly if same ruleId, else reject overlap
                if (Objects.equals(rule.getRuleId(), peer.getRuleId())) {
                    peer.setStatus("RETIRED");
                    ruleMapper.updateById(peer);
                } else {
                    throw BizException.conflict("同级别佣金规则有效期存在重叠（冲突规则ID: " + peer.getId() + "）");
                }
            }
        }

        rule.setStatus("PUBLISHED");
        ruleMapper.updateById(rule);
        auditService.record("RULE_PUBLISH", "commission_rule_version", id, null,
                Map.of("status", "PUBLISHED", "rate", rule.getRate()), "发布佣金规则");
        return rule;
    }

    public Optional<CommissionRuleVersion> findApplicableRule(Long partnerId, Long categoryId, Long productId, LocalDateTime at) {
        List<CommissionRuleVersion> active = ruleMapper.selectList(
                new LambdaQueryWrapper<CommissionRuleVersion>().eq(CommissionRuleVersion::getStatus, "PUBLISHED"));

        for (String scope : SCOPE_PRIORITY) {
            for (CommissionRuleVersion r : active) {
                if (!scope.equals(r.getScope())) continue;
                if (!isEffectiveAt(r, at)) continue;
                boolean match = switch (scope) {
                    case "PARTNER_PRODUCT" -> Objects.equals(r.getPartnerId(), partnerId) && Objects.equals(r.getProductId(), productId);
                    case "PARTNER_CATEGORY" -> Objects.equals(r.getPartnerId(), partnerId) && Objects.equals(r.getCategoryId(), categoryId);
                    case "PARTNER_DEFAULT" -> Objects.equals(r.getPartnerId(), partnerId);
                    case "CATEGORY_DEFAULT" -> Objects.equals(r.getCategoryId(), categoryId);
                    case "PLATFORM_DEFAULT" -> true;
                    default -> false;
                };
                if (match) return Optional.of(r);
            }
        }
        return Optional.empty();
    }

    private boolean isEffectiveAt(CommissionRuleVersion r, LocalDateTime at) {
        boolean afterStart = r.getValidFrom() == null || !at.isBefore(r.getValidFrom());
        boolean beforeEnd = r.getValidTo() == null || at.isBefore(r.getValidTo());
        return afterStart && beforeEnd;
    }

    private boolean isOverlapping(LocalDateTime s1, LocalDateTime e1, LocalDateTime s2, LocalDateTime e2) {
        LocalDateTime maxEnd = LocalDateTime.of(9999, 12, 31, 23, 59, 59);
        LocalDateTime end1 = e1 == null ? maxEnd : e1;
        LocalDateTime end2 = e2 == null ? maxEnd : e2;
        return s1.isBefore(end2) && s2.isBefore(end1);
    }

    private void validateRate(BigDecimal rate) {
        if (rate == null || rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw BizException.badRequest("佣金比例必须在 0 至 1（0%–100%）之间");
        }
        SystemConfig cfg = configMapper.selectById("commission.max_rate");
        BigDecimal maxRate = cfg != null ? new BigDecimal(cfg.getConfigValue()) : new BigDecimal("0.500000");
        if (rate.compareTo(maxRate) > 0) {
            throw BizException.badRequest("佣金比例超出公司配置上限: " + maxRate);
        }
    }
}

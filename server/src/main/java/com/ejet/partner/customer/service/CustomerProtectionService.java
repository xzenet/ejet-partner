package com.ejet.partner.customer.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.entity.CustomerAssignmentHistory;
import com.ejet.partner.customer.mapper.CustomerAssignmentCurrentMapper;
import com.ejet.partner.customer.mapper.CustomerAssignmentHistoryMapper;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.Notification;
import com.ejet.partner.system.mapper.NotificationMapper;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Customer Protection Lifecycle State Machine:
 * LEAD_PROTECTED (30d) -> OPP_PROTECTED (90~180d) -> DEAL_BOUND (365d rolling) -> RELEASED
 */
@Service
@RequiredArgsConstructor
public class CustomerProtectionService {
    public static final int DEFAULT_LEAD_DAYS = 30;
    public static final int DEFAULT_OPP_DAYS = 180;
    public static final int DEFAULT_DEAL_DAYS = 365;
    public static final int MAX_RENEW_COUNT = 2;

    private final CustomerAssignmentCurrentMapper currentMapper;
    private final CustomerAssignmentHistoryMapper historyMapper;
    private final PartnerMapper partnerMapper;
    private final NotificationMapper notificationMapper;
    private final AuditService auditService;

    @Transactional
    public CustomerAssignmentCurrent promoteToOpportunity(Long customerId, Integer days, String reason) {
        CustomerAssignmentCurrent cur = currentMapper.selectByCustomerIdForUpdate(customerId);
        if (cur == null || cur.getPartnerId() == null || "RELEASED".equals(cur.getProtectionStage())) {
            throw BizException.notFound("客户当前无生效归属");
        }
        int oppDays = (days != null && days >= 30 && days <= 365) ? days : DEFAULT_OPP_DAYS;
        String before = cur.getProtectionStage();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        cur.setProtectionStage("OPP_PROTECTED");
        cur.setProtectionUntil(now.plusDays(oppDays));
        currentMapper.updateById(cur);

        auditService.record("PROTECTION_PROMOTE_OPP", "customer", customerId,
                Map.of("stage", before),
                Map.of("stage", "OPP_PROTECTED", "protectionUntil", cur.getProtectionUntil().toString()),
                reason == null ? "商机立项审核通过" : reason);
        return cur;
    }

    /**
     * Called automatically when an order is confirmed for a customer.
     * Transitions to DEAL_BOUND (365d) and rolls protection_until forward on repeat orders.
     */
    @Transactional
    public void onOrderConfirmed(Long customerId) {
        CustomerAssignmentCurrent cur = currentMapper.selectByCustomerIdForUpdate(customerId);
        if (cur == null || cur.getPartnerId() == null || "RELEASED".equals(cur.getProtectionStage())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (cur.getFirstDealAt() == null) {
            cur.setFirstDealAt(now);
        }
        cur.setProtectionStage("DEAL_BOUND");
        LocalDateTime base = (cur.getProtectionUntil() != null && cur.getProtectionUntil().isAfter(now))
                ? cur.getProtectionUntil() : now;
        // Rolling extension: at least 365 days from now (or extend existing deal bound)
        LocalDateTime extended = base.plusDays(DEFAULT_DEAL_DAYS);
        LocalDateTime cap = now.plusDays(DEFAULT_DEAL_DAYS * 2L);
        cur.setProtectionUntil(extended.isAfter(cap) ? cap : extended);
        currentMapper.updateById(cur);
    }

    @Transactional
    public CustomerAssignmentCurrent renewProtection(Long customerId, Long partnerId, Integer extendDays, String reason) {
        CustomerAssignmentCurrent cur = currentMapper.selectByCustomerIdForUpdate(customerId);
        if (cur == null || !partnerId.equals(cur.getPartnerId()) || "RELEASED".equals(cur.getProtectionStage())) {
            throw BizException.notFound("资源不存在");
        }
        int used = cur.getRenewCount() == null ? 0 : cur.getRenewCount();
        if (used >= MAX_RENEW_COUNT) {
            throw BizException.conflict("已达到最大续期次数上限（" + MAX_RENEW_COUNT + " 次）");
        }
        int addDays = (extendDays != null && extendDays >= 15 && extendDays <= 90) ? extendDays : 30;
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime base = (cur.getProtectionUntil() != null && cur.getProtectionUntil().isAfter(now))
                ? cur.getProtectionUntil() : now;
        cur.setProtectionUntil(base.plusDays(addDays));
        cur.setRenewCount(used + 1);
        currentMapper.updateById(cur);

        auditService.record("PROTECTION_RENEW", "customer", customerId,
                Map.of("renewCount", used),
                Map.of("renewCount", cur.getRenewCount(), "protectionUntil", cur.getProtectionUntil().toString()),
                reason == null ? "渠道申请续期" : reason);
        return cur;
    }

    /**
     * Scheduled Job 1: Sends 7-day and 1-day expiry warning notifications.
     */
    @Transactional
    public int scanAndNotifyExpiring(LocalDateTime nowUtc) {
        LocalDateTime now = nowUtc != null ? nowUtc : LocalDateTime.now(ZoneOffset.UTC);
        List<CustomerAssignmentCurrent> active = currentMapper.selectList(
                new LambdaQueryWrapper<CustomerAssignmentCurrent>()
                        .in(CustomerAssignmentCurrent::getProtectionStage, List.of("LEAD_PROTECTED", "OPP_PROTECTED", "DEAL_BOUND"))
                        .isNotNull(CustomerAssignmentCurrent::getProtectionUntil)
                        .gt(CustomerAssignmentCurrent::getProtectionUntil, now)
                        .le(CustomerAssignmentCurrent::getProtectionUntil, now.plusDays(7)));

        int sent = 0;
        for (CustomerAssignmentCurrent cur : active) {
            if (cur.getPartnerId() == null) continue;
            long daysLeft = ChronoUnit.DAYS.between(now, cur.getProtectionUntil());
            if (daysLeft <= 7) {
                Partner p = partnerMapper.selectById(cur.getPartnerId());
                if (p == null) continue;
                Notification n = new Notification();
                n.setReceiverUserId(p.getUserId());
                n.setType("PROTECTION_EXPIRY_WARNING");
                n.setPayload("{\"customerId\":" + cur.getCustomerId() + ",\"daysLeft\":" + daysLeft + ",\"stage\":\"" + cur.getProtectionStage() + "\"}");
                n.setState("UNREAD");
                n.setSentAt(now);
                notificationMapper.insert(n);
                sent++;
            }
        }
        return sent;
    }

    /**
     * Scheduled Job 2: Automatically releases expired customer bindings to RELEASED.
     * Preserves all historical orders' partner_id_snapshot untouched.
     */
    @Transactional
    public int autoReleaseExpired(LocalDateTime nowUtc) {
        LocalDateTime now = nowUtc != null ? nowUtc : LocalDateTime.now(ZoneOffset.UTC);
        List<CustomerAssignmentCurrent> expired = currentMapper.selectList(
                new LambdaQueryWrapper<CustomerAssignmentCurrent>()
                        .in(CustomerAssignmentCurrent::getProtectionStage, List.of("LEAD_PROTECTED", "OPP_PROTECTED", "DEAL_BOUND"))
                        .isNotNull(CustomerAssignmentCurrent::getProtectionUntil)
                        .le(CustomerAssignmentCurrent::getProtectionUntil, now));

        int releasedCount = 0;
        for (CustomerAssignmentCurrent item : expired) {
            CustomerAssignmentCurrent cur = currentMapper.selectByCustomerIdForUpdate(item.getCustomerId());
            if (cur == null || "RELEASED".equals(cur.getProtectionStage())) continue;

            String prevStage = cur.getProtectionStage();
            Long prevPartnerId = cur.getPartnerId();
            String reason = prevStage + "_EXPIRED";

            if (cur.getAssignmentId() != null) {
                CustomerAssignmentHistory hist = historyMapper.selectById(cur.getAssignmentId());
                if (hist != null && hist.getEffectiveTo() == null) {
                    hist.setEffectiveTo(now);
                    historyMapper.updateById(hist);
                }
            }

            currentMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<CustomerAssignmentCurrent>()
                    .eq(CustomerAssignmentCurrent::getCustomerId, cur.getCustomerId())
                    .set(CustomerAssignmentCurrent::getPartnerId, null)
                    .set(CustomerAssignmentCurrent::getProtectionStage, "RELEASED")
                    .set(CustomerAssignmentCurrent::getReleasedAt, now)
                    .set(CustomerAssignmentCurrent::getReleasedReason, reason));

            auditService.recordAs(null, "system", "PROTECTION_AUTO_RELEASE", "customer", cur.getCustomerId(),
                    Map.of("partnerId", String.valueOf(prevPartnerId), "stage", prevStage),
                    Map.of("stage", "RELEASED", "reason", reason),
                    "保护期到期自动释放");
            releasedCount++;
        }
        return releasedCount;
    }
}

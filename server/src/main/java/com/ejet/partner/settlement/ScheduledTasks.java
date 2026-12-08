package com.ejet.partner.settlement;

import com.ejet.partner.customer.service.CustomerProtectionService;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledTasks {
    private final LedgerService ledgerService;
    private final CustomerProtectionService protectionService;
    private final AuditService auditService;

    /**
     * Job 1: Daily protection expiry reminder at 09:00 Asia/Shanghai (01:00 UTC).
     */
    @Scheduled(cron = "0 0 1 * * *", zone = "UTC")
    public void bindingExpiryReminderJob() {
        int sent = protectionService.scanAndNotifyExpiring(LocalDateTime.now(ZoneOffset.UTC));
        log.info("Binding expiry reminder job completed: {} notifications sent", sent);
    }

    /**
     * Job 2: Daily protection auto-release at 00:10 Asia/Shanghai (16:10 UTC).
     */
    @Scheduled(cron = "0 10 16 * * *", zone = "UTC")
    public void bindingAutoReleaseJob() {
        int released = protectionService.autoReleaseExpired(LocalDateTime.now(ZoneOffset.UTC));
        log.info("Binding auto-release job completed: {} expired bindings released", released);
    }

    /**
     * Job 3: Daily ledger reconciliation at 02:00 UTC (10:00 Asia/Shanghai).
     * Idempotent read-only check; records anomaly alerts to business_audit if unhealthy.
     */
    @Scheduled(cron = "0 0 2 * * *", zone = "UTC")
    public void dailyReconciliation() {
        Map<String, Object> report = ledgerService.reconcileAll();
        boolean healthy = Boolean.TRUE.equals(report.get("healthy"));
        if (!healthy) {
            log.error("LEDGER RECONCILIATION ANOMALY DETECTED: {}", report);
            auditService.recordAs(null, "system", "RECONCILIATION_ANOMALY", "ledger", "ALL", null, report, "每日定时对账发现账本异常");
        } else {
            log.info("Daily ledger reconciliation passed: {} partners checked", report.get("checkedPartners"));
        }
    }
}

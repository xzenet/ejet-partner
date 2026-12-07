package com.ejet.partner.settlement;

import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledTasks {
    private final LedgerService ledgerService;
    private final AuditService auditService;

    /**
     * Daily ledger reconciliation at 02:00 UTC (10:00 Asia/Shanghai).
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

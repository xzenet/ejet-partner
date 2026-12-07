package com.ejet.partner.system.service;

import com.ejet.partner.security.LoginUser;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.BusinessAudit;
import com.ejet.partner.system.mapper.BusinessAuditMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwordHash", "phone", "bankAccount", "account", "encryptedAccount", "encryptedPhone"
    );

    private final BusinessAuditMapper auditMapper;
    private final ObjectMapper objectMapper;

    public void record(String action, String targetType, Object targetId, Object before, Object after, String reason) {
        Long actorId = null;
        String actorRole = "system";
        try {
            LoginUser u = SecurityUtils.currentUser();
            actorId = u.getUserId();
            actorRole = SecurityUtils.primaryRole();
        } catch (Exception ignored) {
            // system/scheduled or pre-auth action
        }
        recordAs(actorId, actorRole, action, targetType, targetId, before, after, reason);
    }

    public void recordAs(Long actorId, String actorRole, String action, String targetType, Object targetId,
                         Object before, Object after, String reason) {
        BusinessAudit audit = new BusinessAudit();
        audit.setActorId(actorId);
        audit.setActorRole(actorRole);
        audit.setAction(action);
        audit.setTargetType(targetType);
        audit.setTargetId(targetId == null ? null : String.valueOf(targetId));
        audit.setBeforeRedacted(toRedactedJson(before));
        audit.setAfterRedacted(toRedactedJson(after));
        audit.setReason(reason);
        audit.setRequestId(MDC.get("requestId"));
        audit.setOccurredAt(LocalDateTime.now(ZoneOffset.UTC));
        audit.setCreatedBy(actorId);
        auditMapper.insert(audit);
    }

    @SuppressWarnings("unchecked")
    private String toRedactedJson(Object obj) {
        if (obj == null) return null;
        try {
            Map<String, Object> map = objectMapper.convertValue(obj, Map.class);
            Map<String, Object> clean = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : map.entrySet()) {
                if (SENSITIVE_KEYS.contains(e.getKey())) {
                    clean.put(e.getKey(), "[REDACTED]");
                } else {
                    clean.put(e.getKey(), e.getValue());
                }
            }
            return objectMapper.writeValueAsString(clean);
        } catch (Exception e) {
            return "{\"value\":\"[SERIALIZATION_REDACTED]\"}";
        }
    }
}

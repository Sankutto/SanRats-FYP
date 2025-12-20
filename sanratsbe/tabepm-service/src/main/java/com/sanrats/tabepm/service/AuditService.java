package com.sanrats.tabepm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.entity.AuditLog;
import com.sanrats.tabepm.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Service for audit logging.
 * All changes to TABEPM entities are logged here.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    /**
     * Log a CREATE action.
     */
    @Async
    public void logCreate(AuditLog.EntityType entityType, String entityId,
            Object newValue, String performedBy) {
        log(entityType, entityId, AuditLog.Action.CREATE, null, newValue, performedBy);
    }

    /**
     * Log an UPDATE action.
     */
    @Async
    public void logUpdate(AuditLog.EntityType entityType, String entityId,
            Object oldValue, Object newValue, String performedBy) {
        log(entityType, entityId, AuditLog.Action.UPDATE, oldValue, newValue, performedBy);
    }

    /**
     * Log a DELETE action.
     */
    @Async
    public void logDelete(AuditLog.EntityType entityType, String entityId,
            Object oldValue, String performedBy) {
        log(entityType, entityId, AuditLog.Action.DELETE, oldValue, null, performedBy);
    }

    /**
     * Log a BIND action.
     */
    @Async
    public void logBind(String tenantId, String extensionPointKey, String customizationId,
            String performedBy) {
        Map<String, Object> details = Map.of(
                "tenantId", tenantId,
                "extensionPointKey", extensionPointKey,
                "customizationId", customizationId);
        log(AuditLog.EntityType.BINDING, tenantId + ":" + extensionPointKey,
                AuditLog.Action.BIND, null, details, performedBy);
    }

    /**
     * Log an UNBIND action.
     */
    @Async
    public void logUnbind(String tenantId, String extensionPointKey, String customizationId,
            String performedBy) {
        Map<String, Object> details = Map.of(
                "tenantId", tenantId,
                "extensionPointKey", extensionPointKey,
                "customizationId", customizationId);
        log(AuditLog.EntityType.BINDING, tenantId + ":" + extensionPointKey,
                AuditLog.Action.UNBIND, details, null, performedBy);
    }

    /**
     * Log an ACTIVATE action.
     */
    @Async
    public void logActivate(AuditLog.EntityType entityType, String entityId,
            String performedBy) {
        log(entityType, entityId, AuditLog.Action.ACTIVATE, null, null, performedBy);
    }

    /**
     * Log a DEACTIVATE action.
     */
    @Async
    public void logDeactivate(AuditLog.EntityType entityType, String entityId,
            String performedBy) {
        log(entityType, entityId, AuditLog.Action.DEACTIVATE, null, null, performedBy);
    }

    /**
     * Log a LOGIN action.
     */
    @Async
    public void logLogin(String username, String ipAddress, String userAgent) {
        AuditLog auditLog = AuditLog.builder()
                .entityType(AuditLog.EntityType.USER.name())
                .entityId(username)
                .action(AuditLog.Action.LOGIN.name())
                .performedBy(username)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .build();

        try {
            auditLogRepository.save(auditLog);
            log.debug("Logged login for user: {}", username);
        } catch (Exception e) {
            log.error("Failed to log login for user: {}", username, e);
        }
    }

    /**
     * Log a generic change action with string parameters.
     * Used for configurations and other flexible entity types.
     */
    @Async
    public void logChange(String entityType, String entityId, String action,
            Map<String, Object> oldValue, Map<String, Object> newValue,
            String performedBy) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .oldValue(oldValue)
                    .newValue(newValue)
                    .performedBy(performedBy)
                    .build();

            auditLogRepository.save(auditLog);
            log.debug("Audit log created: {} {} {} by {}", action, entityType, entityId, performedBy);
        } catch (Exception e) {
            log.error("Failed to create audit log: {} {} {}", action, entityType, entityId, e);
        }
    }

    /**
     * Core logging method.
     */
    @SuppressWarnings("unchecked")
    private void log(AuditLog.EntityType entityType, String entityId,
            AuditLog.Action action, Object oldValue, Object newValue,
            String performedBy) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .entityType(entityType.name())
                    .entityId(entityId)
                    .action(action.name())
                    .oldValue(convertToMap(oldValue))
                    .newValue(convertToMap(newValue))
                    .performedBy(performedBy)
                    .build();

            auditLogRepository.save(auditLog);
            log.debug("Audit log created: {} {} {} by {}", action, entityType, entityId, performedBy);
        } catch (Exception e) {
            log.error("Failed to create audit log: {} {} {}", action, entityType, entityId, e);
        }
    }

    /**
     * Convert object to Map for JSONB storage.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> convertToMap(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Map) {
            return (Map<String, Object>) obj;
        }
        try {
            return objectMapper.convertValue(obj, Map.class);
        } catch (Exception e) {
            log.warn("Failed to convert object to map: {}", e.getMessage());
            return Map.of("value", obj.toString());
        }
    }

    /**
     * Get audit logs for an entity.
     */
    public List<AuditLog> getLogsForEntity(AuditLog.EntityType entityType, String entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByPerformedAtDesc(
                entityType.name(), entityId);
    }

    /**
     * Get audit logs by entity type.
     */
    public Page<AuditLog> getLogsByEntityType(AuditLog.EntityType entityType, Pageable pageable) {
        return auditLogRepository.findByEntityType(entityType.name(), pageable);
    }

    /**
     * Get recent audit logs.
     */
    public Page<AuditLog> getRecentLogs(Pageable pageable) {
        return auditLogRepository.findRecent(pageable);
    }

    /**
     * Get audit logs within a time range.
     */
    public List<AuditLog> getLogsByTimeRange(LocalDateTime start, LocalDateTime end) {
        return auditLogRepository.findByTimeRange(start, end);
    }
}

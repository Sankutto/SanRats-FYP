package com.workflow.customengine.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.model.PolicyAuditLog;
import com.workflow.customengine.repository.PolicyAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PolicyAuditService {

    private final PolicyAuditLogRepository policyAuditLogRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void recordPolicyChange(PolicyAuditAction action, InjectionPolicy policy, String actor,
                                   String actorRole, Map<String, Object> details) {
        PolicyAuditLog auditLog = new PolicyAuditLog();
        auditLog.setPolicyId(policy.getId());
        auditLog.setTenantId(policy.getTenantId());
        auditLog.setAction(PolicyAuditLog.PolicyAuditAction.valueOf(action.name()));
        auditLog.setActor(actor);
        auditLog.setActorRole(actorRole);
        auditLog.setDetailsJson(toJson(details));
        policyAuditLogRepository.save(auditLog);
        log.info("Recorded policy audit action={} policyId={} tenantId={} actor={}",
            action, policy.getId(), policy.getTenantId(), actor);
    }

    private String toJson(Map<String, Object> details) {
        if (details == null || details.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize policy audit details, storing fallback payload: {}", e.getMessage());
            return "{\"serializationError\":true}";
        }
    }

    public enum PolicyAuditAction {
        CREATED,
        UPDATED,
        DELETED,
        DEACTIVATED,
        VERSION_CREATED,
        ROLLED_BACK,
        SUBMITTED_FOR_APPROVAL,
        APPROVED,
        ACTIVATED,
        RETIRED
    }

    @Transactional(readOnly = true)
    public List<PolicyAuditLog> getAuditLogs(String tenantId, String policyId, Instant from, Instant to) {
        List<PolicyAuditLog> base;
        if (tenantId != null && policyId != null) {
            base = policyAuditLogRepository.findByTenantIdAndPolicyIdOrderByOccurredAtDesc(tenantId, policyId);
        } else if (tenantId != null) {
            base = policyAuditLogRepository.findByTenantIdOrderByOccurredAtDesc(tenantId);
        } else if (policyId != null) {
            base = policyAuditLogRepository.findByPolicyIdOrderByOccurredAtDesc(policyId);
        } else {
            base = policyAuditLogRepository.findAll();
        }

        return base.stream()
            .filter(log -> from == null || !log.getOccurredAt().isBefore(from))
            .filter(log -> to == null || !log.getOccurredAt().isAfter(to))
            .sorted(Comparator.comparing(PolicyAuditLog::getOccurredAt).reversed())
            .collect(Collectors.toList());
    }
}

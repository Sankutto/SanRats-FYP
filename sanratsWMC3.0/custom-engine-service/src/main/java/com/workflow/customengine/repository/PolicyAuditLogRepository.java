package com.workflow.customengine.repository;

import com.workflow.customengine.model.PolicyAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PolicyAuditLogRepository extends JpaRepository<PolicyAuditLog, String> {
    List<PolicyAuditLog> findByTenantIdOrderByOccurredAtDesc(String tenantId);
    List<PolicyAuditLog> findByPolicyIdOrderByOccurredAtDesc(String policyId);
    List<PolicyAuditLog> findByTenantIdAndPolicyIdOrderByOccurredAtDesc(String tenantId, String policyId);
}

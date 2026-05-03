package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(name = "policy_audit_logs", indexes = {
    @Index(name = "idx_policy_audit_policy_id", columnList = "policyId"),
    @Index(name = "idx_policy_audit_tenant_id", columnList = "tenantId"),
    @Index(name = "idx_policy_audit_occurred_at", columnList = "occurredAt")
})
@Data
public class PolicyAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String policyId;

    @Column(nullable = false)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PolicyAuditAction action;

    @Column(nullable = false)
    private String actor;

    @Column(nullable = false)
    private String actorRole;

    @Column(nullable = false)
    private Instant occurredAt = Instant.now();

    @Column(columnDefinition = "TEXT")
    private String detailsJson;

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
}

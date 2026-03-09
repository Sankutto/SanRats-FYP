package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "injection_policies",
    indexes = {
        @Index(
            name = "idx_injection_policy_lookup",
            columnList = "tenantId, processKey, activityId, injectionPoint, active"
        ),
        @Index(
            name = "idx_injection_policy_tenant_process_active",
            columnList = "tenantId, processKey, active"
        )
    }
)
@Data
public class InjectionPolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @Column(nullable = false)
    private String tenantId;
    
    @Column(nullable = false)
    private String processKey;
    
    @Column(nullable = false)
    private String activityId;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InjectionPoint injectionPoint = InjectionPoint.BEFORE;
    
    @Column(nullable = false)
    private String serviceKey;
    
    @Column(nullable = false)
    private String serviceName;

    // Logical identifier shared by all versions of the same policy.
    @Column
    private String policyKey;

    // Monotonic version number within a policyKey.
    @Column
    private Integer version = 1;
    
    private Integer priority = 1;
    
    private Boolean async = false;
    
    private Boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column
    private LifecycleStatus lifecycleStatus = LifecycleStatus.ACTIVE;
    
    // Condition for conditional injection (e.g., "${amount > 10000}")
    @Column(columnDefinition = "TEXT")
    private String condition;
    
    // Timeout in milliseconds
    private Long timeoutMs = 5000L;
    
    // Retry attempts
    private Integer maxRetries = 3;

    @Enumerated(EnumType.STRING)
    @Column
    private FailureMode failureMode = FailureMode.CONTINUE;
    
    private LocalDateTime createdAt = LocalDateTime.now();
    private String createdBy;
    private LocalDateTime approvedAt;
    private String approvedBy;

    @PrePersist
    void prePersist() {
        if (policyKey == null || policyKey.isBlank()) {
            policyKey = UUID.randomUUID().toString();
        }
        if (version == null || version < 1) {
            version = 1;
        }
        if (failureMode == null) {
            failureMode = FailureMode.CONTINUE;
        }
        if (lifecycleStatus == null) {
            lifecycleStatus = Boolean.TRUE.equals(active) ? LifecycleStatus.ACTIVE : LifecycleStatus.DRAFT;
        }
        if (lifecycleStatus == LifecycleStatus.ACTIVE) {
            active = true;
        }
    }
    
    public enum InjectionPoint {
        BEFORE,  // Before activity execution
        AFTER,   // After activity execution
        ON_ERROR // On activity error
    }

    public enum FailureMode {
        CONTINUE,     // Keep workflow running even if injection fails
        FAIL_ACTIVITY // Mark activity/process as failed if injection fails
    }

    public enum LifecycleStatus {
        DRAFT,
        PENDING_APPROVAL,
        APPROVED,
        ACTIVE,
        RETIRED
    }
}

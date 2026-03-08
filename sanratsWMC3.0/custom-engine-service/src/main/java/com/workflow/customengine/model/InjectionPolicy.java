package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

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
    
    private Integer priority = 1;
    
    private Boolean async = false;
    
    private Boolean active = true;
    
    // Condition for conditional injection (e.g., "${amount > 10000}")
    @Column(columnDefinition = "TEXT")
    private String condition;
    
    // Timeout in milliseconds
    private Long timeoutMs = 5000L;
    
    // Retry attempts
    private Integer maxRetries = 3;
    
    private LocalDateTime createdAt = LocalDateTime.now();
    private String createdBy;
    
    public enum InjectionPoint {
        BEFORE,  // Before activity execution
        AFTER,   // After activity execution
        ON_ERROR // On activity error
    }
}

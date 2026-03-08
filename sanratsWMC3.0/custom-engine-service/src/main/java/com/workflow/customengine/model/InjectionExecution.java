package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "injection_executions")
@Data
public class InjectionExecution {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @Column(nullable = false)
    private String processInstanceId;
    
    @Column(nullable = false)
    private String policyId;
    
    @Column(nullable = false)
    private String serviceKey;
    
    @Column(nullable = false)
    private String tenantId;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExecutionStatus status = ExecutionStatus.PENDING;
    
    @Column(columnDefinition = "TEXT")
    private String requestPayload;
    
    @Column(columnDefinition = "TEXT")
    private String responsePayload;
    
    @Column(columnDefinition = "TEXT")
    private String errorMessage;
    
    private Instant startTime = Instant.now();
    private Instant endTime;
    private Long durationMs;
    
    private Integer retryCount = 0;
    
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "injection_trace", joinColumns = @JoinColumn(name = "execution_id"))
    @MapKeyColumn(name = "trace_key")
    @Column(name = "trace_value")
    private Map<String, String> traceContext = new HashMap<>();
    
    public enum ExecutionStatus {
        PENDING,
        IN_PROGRESS,
        SUCCESS,
        FAILED,
        TIMEOUT,
        SKIPPED
    }
}

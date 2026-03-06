package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "process_instances")
@Data
public class ProcessInstance {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @Column(nullable = false)
    private String processDefinitionId;
    
    @Column(nullable = false)
    private String processKey;
    
    @Column(nullable = false)
    private String tenantId;
    
    private String businessKey;
    
    @Column(nullable = false)
    private String currentActivityId;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProcessState state = ProcessState.RUNNING;
    
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "process_variables", joinColumns = @JoinColumn(name = "process_instance_id"))
    @MapKeyColumn(name = "variable_name")
    @Column(name = "variable_value", columnDefinition = "TEXT")
    private Map<String, String> variables = new HashMap<>();
    
    private LocalDateTime startTime = LocalDateTime.now();
    private LocalDateTime endTime;
    private String startedBy;
    
    public enum ProcessState {
        RUNNING,
        WAITING,      // Waiting at receiveTask
        SUSPENDED,
        COMPLETED,
        FAILED
    }
}

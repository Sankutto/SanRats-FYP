package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "user_tasks")
@Data
public class UserTask {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @Column(nullable = false)
    private String processInstanceId;
    
    @Column(nullable = false)
    private String activityId;
    
    @Column(nullable = false)
    private String name;
    
    private String assignee;
    
    @Column(nullable = false)
    private String tenantId;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskState state = TaskState.CREATED;
    
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "task_variables", joinColumns = @JoinColumn(name = "task_id"))
    @MapKeyColumn(name = "variable_name")
    @Column(name = "variable_value", columnDefinition = "TEXT")
    private Map<String, String> variables = new HashMap<>();
    
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime completedAt;
    private String completedBy;
    
    public enum TaskState {
        CREATED,
        COMPLETED,
        CANCELLED
    }
}

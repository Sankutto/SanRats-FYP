package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "activity_definitions")
@Data
public class ActivityDefinition {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @ManyToOne
    @JoinColumn(name = "process_definition_id", nullable = false)
    private ProcessDefinition processDefinition;
    
    @Column(nullable = false)
    private String activityId;
    
    @Column(nullable = false)
    private String activityName;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActivityType activityType;
    
    // For service tasks: message routing key
    private String routingKey;
    
    // For gateways: condition expression
    @Column(columnDefinition = "TEXT")
    private String condition;
    
    // For user tasks: assignee
    private String assignee;
    
    // Next activity ID
    private String nextActivityId;
    
    // Alternative path (for gateways)
    private String alternativeActivityId;
    
    public enum ActivityType {
        START_EVENT,
        END_EVENT,
        SERVICE_TASK,      // Publishes to RabbitMQ
        RECEIVE_TASK,      // Waits for external message
        USER_TASK,         // Human task
        EXCLUSIVE_GATEWAY  // Decision point
    }
}

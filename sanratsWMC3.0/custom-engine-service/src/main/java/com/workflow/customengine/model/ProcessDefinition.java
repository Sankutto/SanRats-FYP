package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "process_definitions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"process_key", "tenant_id"})
)
@Data
public class ProcessDefinition {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @Column(nullable = false)
    private String processKey;
    
    @Column(nullable = false)
    private String name;
    
    private Integer version = 1;
    
    @Column(nullable = false)
    private String tenantId;
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @OneToMany(mappedBy = "processDefinition", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ActivityDefinition> activities;
    
    private LocalDateTime createdAt = LocalDateTime.now();
    private String createdBy;
    
    private boolean active = true;
}

package com.workflow.engine.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Tenant entity for multi-tenant isolation.
 * 
 * Each tenant represents an organization/company using the platform.
 * Flowable's native tenant support uses this tenantId in all tables.
 */
@Entity
@Table(name = "tenants")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Tenant {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false, length = 100)
    private String tenantId;  // e.g., "company-a"
    
    @Column(nullable = false)
    private String name;  // e.g., "Acme Corp"
    
    private String description;
    
    @Column(length = 50)
    private String plan;  // e.g., "starter", "professional", "premium"
    
    @Column(nullable = false)
    private Boolean active = true;
    
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    private LocalDateTime updatedAt;
}

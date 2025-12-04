package com.sanrats.employee.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Employee entity.
 * 
 * Note: No @Table(schema="...") annotation needed!
 * 
 * With Hibernate multi-tenancy SCHEMA strategy, the schema is set dynamically
 * at runtime based on the current tenant context. The TenantConnectionProvider
 * sets the PostgreSQL search_path before each database operation.
 * 
 * This means the same entity class works for all tenants, and data is
 * automatically isolated to the correct schema.
 */
@Entity
@Table(name = "employee")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(length = 100)
    private String department;

    @Column(length = 100)
    private String position;

    @Column(name = "hire_date")
    private LocalDate hireDate;

    @Column(length = 20)
    @Builder.Default
    private String status = "ACTIVE";

    /**
     * Flexible metadata field for tenant-specific data.
     * Stored as JSONB in PostgreSQL.
     * 
     * Examples:
     * - TechCorp: {"githubUsername": "john-smith", "slackId": "U12345"}
     * - HealthCare: {"licenseNumber": "MD12345", "specialization": "Cardiology"}
     * - Manufacturing: {"safetyCertId": "CERT-001", "shiftPreference": "Day"}
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

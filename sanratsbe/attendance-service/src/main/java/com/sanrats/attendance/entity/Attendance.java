package com.sanrats.attendance.entity;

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
 * Attendance record entity.
 * 
 * Note: No @Table(schema="...") annotation needed!
 * Schema is set dynamically by Hibernate multi-tenancy.
 */
@Entity
@Table(name = "attendance", uniqueConstraints = {
        @UniqueConstraint(columnNames = { "employee_id", "date" })
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "check_in_time")
    private LocalDateTime checkInTime;

    @Column(name = "check_out_time")
    private LocalDateTime checkOutTime;

    /**
     * Attendance status.
     * Values: PRESENT, ABSENT, LATE, HALF_DAY, ON_LEAVE
     */
    @Column(length = 20)
    @Builder.Default
    private String status = "PRESENT";

    @Column(columnDefinition = "TEXT")
    private String notes;

    /**
     * Flexible metadata for tenant-specific data.
     * Examples:
     * - TechCorp: {"remoteWork": true, "workLocation": "Home"}
     * - HealthCare: {"ward": "ICU", "shiftType": "Night"}
     * - Manufacturing: {"productionLine": "A", "safetyCheckCompleted": true}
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

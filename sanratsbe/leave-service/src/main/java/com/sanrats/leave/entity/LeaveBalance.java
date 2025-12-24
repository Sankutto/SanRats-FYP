package com.sanrats.leave.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entity representing an employee's leave balance for a specific type and year.
 */
@Entity
@Table(name = "leave_balance", uniqueConstraints = {
        @UniqueConstraint(columnNames = { "employee_id", "leave_type", "year" })
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type", nullable = false, length = 50)
    private String leaveType;

    @Column(nullable = false)
    private Integer year;

    @Column(name = "entitled_days", nullable = false)
    @Builder.Default
    private Integer entitledDays = 0;

    @Column(name = "used_days", nullable = false)
    @Builder.Default
    private Integer usedDays = 0;

    @Column(name = "carried_over_days", nullable = false)
    @Builder.Default
    private Integer carriedOverDays = 0;

    @Column(name = "pending_days", nullable = false)
    @Builder.Default
    private Integer pendingDays = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Calculate available balance.
     */
    public int getAvailableBalance() {
        return entitledDays + carriedOverDays - usedDays - pendingDays;
    }

    /**
     * Calculate total entitlement (including carryover).
     */
    public int getTotalEntitlement() {
        return entitledDays + carriedOverDays;
    }

    /**
     * Check if employee has sufficient balance.
     */
    public boolean hasSufficientBalance(int requestedDays) {
        return getAvailableBalance() >= requestedDays;
    }

    /**
     * Reserve days for a pending request.
     */
    public void reserveDays(int days) {
        this.pendingDays += days;
    }

    /**
     * Release reserved days (for rejected/cancelled requests).
     */
    public void releaseDays(int days) {
        this.pendingDays = Math.max(0, this.pendingDays - days);
    }

    /**
     * Confirm usage (convert pending to used).
     */
    public void confirmUsage(int days) {
        this.pendingDays = Math.max(0, this.pendingDays - days);
        this.usedDays += days;
    }
}
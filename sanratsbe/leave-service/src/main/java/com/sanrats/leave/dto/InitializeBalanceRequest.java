package com.sanrats.leave.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Request to initialize leave balances for an employee.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitializeBalanceRequest {

    /**
     * The employee ID
     */
    @NotNull(message = "Employee ID is required")
    private Long employeeId;

    /**
     * The year to initialize balances for (defaults to current year)
     */
    private Integer year;

    /**
     * Specific leave types to initialize (defaults to all configured types)
     */
    private List<String> leaveTypes;

    /**
     * Custom entitlements per leave type (overrides defaults)
     * Key: leave type, Value: entitled days
     */
    private Map<String, Integer> customEntitlements;

    /**
     * Days to carry over from previous year per leave type
     * Key: leave type, Value: days to carry over
     */
    private Map<String, Integer> carryOverDays;

    /**
     * Whether to force re-initialization if balance already exists
     */
    @Builder.Default
    private boolean forceReinitialize = false;
}

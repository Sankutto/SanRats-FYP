package com.sanrats.leave.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for leave balance information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveBalanceDTO {

    private Long id;
    private Long employeeId;
    private String leaveType;
    private Integer year;
    private Integer entitledDays;
    private Integer usedDays;
    private Integer carriedOverDays;
    private Integer pendingDays;
    private Integer availableBalance;
    private Integer totalEntitlement;
}
package com.sanrats.leave.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Response from leave eligibility check.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveEligibilityResponse {

    private boolean eligible;
    private Long employeeId;
    private String leaveType;
    private Integer requestedDays;
    private Integer availableBalance;
    private Integer entitledDays;
    private Integer usedDays;

    @Builder.Default
    private List<String> reasons = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    public static LeaveEligibilityResponse eligible(Long employeeId, String leaveType,
            int requestedDays, int availableBalance) {
        return LeaveEligibilityResponse.builder()
                .eligible(true)
                .employeeId(employeeId)
                .leaveType(leaveType)
                .requestedDays(requestedDays)
                .availableBalance(availableBalance)
                .build();
    }

    public static LeaveEligibilityResponse notEligible(Long employeeId, String leaveType,
            int requestedDays, String reason) {
        LeaveEligibilityResponse response = LeaveEligibilityResponse.builder()
                .eligible(false)
                .employeeId(employeeId)
                .leaveType(leaveType)
                .requestedDays(requestedDays)
                .build();
        response.getReasons().add(reason);
        return response;
    }

    public LeaveEligibilityResponse addReason(String reason) {
        this.reasons.add(reason);
        return this;
    }

    public LeaveEligibilityResponse addWarning(String warning) {
        this.warnings.add(warning);
        return this;
    }
}
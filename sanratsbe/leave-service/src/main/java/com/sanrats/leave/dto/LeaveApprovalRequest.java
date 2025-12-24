package com.sanrats.leave.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request for approving or rejecting a leave request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveApprovalRequest {

    @NotNull(message = "Leave ID is required")
    private Long leaveId;

    @NotNull(message = "Approved flag is required")
    private Boolean approved;

    private Long approverId;
    private String approverName;
    private String rejectionReason;
    private String comments;
}
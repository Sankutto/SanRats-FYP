package com.sanrats.leave.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Response from leave approval process.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveApprovalResponse {

    private Long leaveId;
    private String status; // APPROVED, REJECTED, PENDING_NEXT_LEVEL
    private boolean finalApproval;
    private int currentApprovalLevel;
    private int requiredApprovalLevels;
    private String approverName;
    private LocalDateTime approvedAt;
    private String rejectionReason;
    private String message;

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    public static LeaveApprovalResponse approved(Long leaveId, String approverName) {
        return LeaveApprovalResponse.builder()
                .leaveId(leaveId)
                .status("APPROVED")
                .finalApproval(true)
                .approverName(approverName)
                .approvedAt(LocalDateTime.now())
                .message("Leave request approved successfully")
                .build();
    }

    public static LeaveApprovalResponse rejected(Long leaveId, String approverName, String reason) {
        return LeaveApprovalResponse.builder()
                .leaveId(leaveId)
                .status("REJECTED")
                .finalApproval(true)
                .approverName(approverName)
                .rejectionReason(reason)
                .approvedAt(LocalDateTime.now())
                .message("Leave request rejected: " + reason)
                .build();
    }

    public static LeaveApprovalResponse pendingNextLevel(Long leaveId, int currentLevel, int requiredLevels) {
        return LeaveApprovalResponse.builder()
                .leaveId(leaveId)
                .status("PENDING_NEXT_LEVEL")
                .finalApproval(false)
                .currentApprovalLevel(currentLevel)
                .requiredApprovalLevels(requiredLevels)
                .approvedAt(LocalDateTime.now())
                .message("Approved at level " + currentLevel + ", pending level " + (currentLevel + 1))
                .build();
    }
}
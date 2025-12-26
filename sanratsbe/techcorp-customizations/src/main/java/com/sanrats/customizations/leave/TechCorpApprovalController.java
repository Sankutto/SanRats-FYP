package com.sanrats.customizations.leave;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * TechCorp Leave Approval Customization.
 * 
 * Extension Point: leave.approval.workflow (REPLACE mode)
 * 
 * TechCorp approval workflow:
 * - Single-level approval (manager only)
 * - Auto-approve if backup is assigned
 * - Check for project deadlines conflicts
 * - Notify team via Slack
 */
@RestController
@RequestMapping("/api/customizations/leave/approval")
@Slf4j
public class TechCorpApprovalController {

    // Simulated project data
    private static final Map<Long, String> EMPLOYEE_PROJECTS = Map.of(
            1L, "PROJECT_ALPHA",
            2L, "PROJECT_BETA",
            3L, "PROJECT_ALPHA"
    );

    private static final Map<String, Set<Long>> PROJECT_DEADLINES = Map.of(
            "PROJECT_ALPHA", Set.of(15L, 28L, 29L, 30L), // Days of month with deadlines
            "PROJECT_BETA", Set.of(1L, 15L)
    );

    /**
     * Process leave approval with TechCorp-specific workflow.
     * Called by TABEPM SDK to completely replace default approval logic.
     */
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> processApproval(@RequestBody Map<String, Object> request) {
        log.info("TechCorp approval customization invoked");

        // Extract the approval request from arguments
        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        @SuppressWarnings("unchecked")
        Map<String, Object> approvalRequest = (Map<String, Object>) args.get(0);

        Long leaveId = getLong(approvalRequest, "leaveId");
        Boolean approved = (Boolean) approvalRequest.get("approved");
        Long approverId = getLong(approvalRequest, "approverId");
        String approverName = (String) approvalRequest.getOrDefault("approverName", "TechCorp Manager");
        String rejectionReason = (String) approvalRequest.get("rejectionReason");

        // Get leave context (would come from TABEPM context in real implementation)
        @SuppressWarnings("unchecked")
        Map<String, Object> context = (Map<String, Object>) request.getOrDefault("context", new HashMap<>());
        Long employeeId = getLong(context, "employeeId");
        if (employeeId == null) employeeId = 1L; // Default for demo

        Map<String, Object> result = new HashMap<>();
        List<String> notifications = new ArrayList<>();

        if (approved) {
            // TechCorp auto-approval checks
            AutoApprovalResult autoCheck = checkAutoApproval(employeeId, context);
            
            if (autoCheck.canAutoApprove) {
                // Auto-approved
                result.put("leaveId", leaveId);
                result.put("status", "APPROVED");
                result.put("approved", true);
                result.put("approvedBy", approverId);
                result.put("approvedByName", "Auto-Approved (TechCorp Policy)");
                result.put("approvedAt", LocalDateTime.now().toString());
                result.put("approvalLevel", 1);
                result.put("requiredLevels", 1);

                notifications.add("Leave auto-approved: backup assigned and no deadline conflicts");
                notifications.add("Slack notification sent to #" + getTeamChannel(employeeId));
            } else {
                // Check for deadline conflicts
                if (autoCheck.hasDeadlineConflict) {
                    result.put("leaveId", leaveId);
                    result.put("status", "PENDING_REVIEW");
                    result.put("approved", false);
                    result.put("approvedBy", approverId);
                    result.put("approvedByName", approverName);
                    result.put("message", "Pending additional review: leave dates conflict with project deadlines");
                    
                    notifications.add("Leave request flagged for deadline conflict review");
                    notifications.add("PM notified via Slack");
                } else {
                    // Standard approval
                    result.put("leaveId", leaveId);
                    result.put("status", "APPROVED");
                    result.put("approved", true);
                    result.put("approvedBy", approverId);
                    result.put("approvedByName", approverName);
                    result.put("approvedAt", LocalDateTime.now().toString());
                    result.put("approvalLevel", 1);
                    result.put("requiredLevels", 1);

                    notifications.add("Leave approved by " + approverName);
                    notifications.add("Slack notification sent to #" + getTeamChannel(employeeId));
                }
            }

            // Always notify about backup requirement
            if (!autoCheck.hasBackup) {
                notifications.add("REMINDER: Please assign a backup before your leave starts");
            }
        } else {
            // Rejection
            result.put("leaveId", leaveId);
            result.put("status", "REJECTED");
            result.put("approved", false);
            result.put("approvedBy", approverId);
            result.put("approvedByName", approverName);
            result.put("rejectionReason", rejectionReason != null ? rejectionReason : "No reason provided");
            result.put("approvedAt", LocalDateTime.now().toString());

            notifications.add("Leave rejected by " + approverName);
            notifications.add("Employee notified via Slack DM");
        }

        // Add metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("workflowType", "TECHCORP_PROJECT_BASED");
        metadata.put("tenantId", "tenant_001");
        metadata.put("processedAt", LocalDateTime.now().toString());
        metadata.put("notifications", notifications);
        metadata.put("project", EMPLOYEE_PROJECTS.getOrDefault(employeeId, "UNASSIGNED"));
        result.put("metadata", metadata);

        log.info("TechCorp approval result for leave {}: status={}", leaveId, result.get("status"));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result
        ));
    }

    private AutoApprovalResult checkAutoApproval(Long employeeId, Map<String, Object> context) {
        AutoApprovalResult result = new AutoApprovalResult();

        // Check 1: Is backup assigned?
        result.hasBackup = simulateBackupCheck(employeeId);

        // Check 2: Any deadline conflicts?
        String project = EMPLOYEE_PROJECTS.get(employeeId);
        if (project != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> leaveDetails = (Map<String, Object>) context.get("leaveDetails");
            if (leaveDetails != null) {
                result.hasDeadlineConflict = checkDeadlineConflict(project, leaveDetails);
            }
        }

        // Auto-approve if backup assigned and no deadline conflict
        result.canAutoApprove = result.hasBackup && !result.hasDeadlineConflict;

        return result;
    }

    private boolean simulateBackupCheck(Long employeeId) {
        // Simulate checking if employee has assigned backup
        // In real implementation, would check project management system
        return employeeId % 2 == 0; // Even IDs have backups assigned
    }

    private boolean checkDeadlineConflict(String project, Map<String, Object> leaveDetails) {
        // Check if leave dates overlap with project deadlines
        Set<Long> deadlineDays = PROJECT_DEADLINES.get(project);
        if (deadlineDays == null) return false;

        // Simplified check - in real implementation would parse dates
        return false; // Assume no conflict for demo
    }

    private String getTeamChannel(Long employeeId) {
        String project = EMPLOYEE_PROJECTS.getOrDefault(employeeId, "general");
        return project.toLowerCase().replace("_", "-");
    }

    private Long getLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Long) return (Long) value;
        if (value instanceof Integer) return ((Integer) value).longValue();
        if (value instanceof String) return Long.parseLong((String) value);
        return null;
    }

    private static class AutoApprovalResult {
        boolean canAutoApprove = false;
        boolean hasBackup = false;
        boolean hasDeadlineConflict = false;
    }
}

package com.sanrats.customizations.leave;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * HealthCare Inc Leave Approval Customization.
 * 
 * Extension Point: leave.approval.workflow (REPLACE mode)
 * 
 * HealthCare approval workflow:
 * - 3-level approval for extended leave (>5 days)
 *   Level 1: Direct Supervisor
 *   Level 2: Department Head
 *   Level 3: HR Committee
 * - 2-level for standard leave (<=5 days)
 *   Level 1: Direct Supervisor
 *   Level 2: Department Head
 * - Patient coverage verification for clinical staff
 * - Minimum staffing level checks
 */
@RestController
@RequestMapping("/api/customizations/leave/approval")
@Slf4j
public class HealthCareApprovalController {

    private static final Set<String> CLINICAL_DEPARTMENTS = Set.of(
            "Nursing", "Physicians", "Surgery", "Emergency", "ICU", "Pediatrics"
    );

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> processApproval(@RequestBody Map<String, Object> request) {
        log.info("HealthCare approval customization invoked");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        @SuppressWarnings("unchecked")
        Map<String, Object> approvalRequest = (Map<String, Object>) args.get(0);

        Long leaveId = getLong(approvalRequest, "leaveId");
        Boolean approved = (Boolean) approvalRequest.get("approved");
        Long approverId = getLong(approvalRequest, "approverId");
        String approverName = (String) approvalRequest.getOrDefault("approverName", "HealthCare Approver");
        String rejectionReason = (String) approvalRequest.get("rejectionReason");
        Integer currentLevel = getInt(approvalRequest, "currentLevel");
        if (currentLevel == null) currentLevel = 0;

        // Get context for determining approval requirements
        @SuppressWarnings("unchecked")
        Map<String, Object> context = (Map<String, Object>) request.getOrDefault("context", new HashMap<>());
        Integer daysRequested = getInt(context, "daysCount");
        if (daysRequested == null) daysRequested = 1;
        String department = (String) context.getOrDefault("department", "General");
        boolean isClinical = CLINICAL_DEPARTMENTS.contains(department);

        // Determine required levels
        int requiredLevels;
        if (daysRequested > 5) {
            requiredLevels = 3; // Extended leave needs HR committee
        } else {
            requiredLevels = 2; // Standard leave needs dept head
        }

        Map<String, Object> result = new HashMap<>();
        List<String> notifications = new ArrayList<>();
        List<String> approvalChain = new ArrayList<>();

        if (approved) {
            int nextLevel = currentLevel + 1;

            // Add approver to chain
            String levelTitle = getLevelTitle(nextLevel);
            approvalChain.add(levelTitle + ": " + approverName);

            // Check clinical coverage requirements
            if (isClinical && nextLevel == 1) {
                boolean coverageVerified = simulateCoverageCheck(context);
                if (!coverageVerified) {
                    result.put("leaveId", leaveId);
                    result.put("status", "PENDING_COVERAGE");
                    result.put("approved", false);
                    result.put("message", "Patient coverage must be arranged before approval can proceed");
                    result.put("currentApprovalLevel", currentLevel);
                    result.put("requiredApprovalLevels", requiredLevels);
                    
                    notifications.add("Coverage verification required - Charge Nurse notified");
                    
                    Map<String, Object> metadata = new HashMap<>();
                    metadata.put("workflowType", "HEALTHCARE_MULTI_LEVEL");
                    metadata.put("requiresCoverage", true);
                    metadata.put("tenantId", "tenant_002");
                    result.put("metadata", metadata);
                    
                    return ResponseEntity.ok(Map.of("success", true, "result", result));
                }
            }

            // Check minimum staffing
            if (isClinical) {
                boolean staffingOk = simulateStaffingCheck(department, context);
                if (!staffingOk) {
                    notifications.add("WARNING: Department will be at minimum staffing during this period");
                }
            }

            if (nextLevel >= requiredLevels) {
                // Final approval
                result.put("leaveId", leaveId);
                result.put("status", "APPROVED");
                result.put("approved", true);
                result.put("approvedBy", approverId);
                result.put("approvedByName", approverName);
                result.put("approvedAt", LocalDateTime.now().toString());
                result.put("approvalLevel", nextLevel);
                result.put("requiredLevels", requiredLevels);
                result.put("approvalChain", approvalChain);

                notifications.add("Leave fully approved through " + requiredLevels + "-level workflow");
                notifications.add("Email notification sent to employee");
                notifications.add("Calendar blocking request sent to scheduling system");
            } else {
                // Pending next level
                String nextApprover = getNextApprover(nextLevel + 1, department);
                
                result.put("leaveId", leaveId);
                result.put("status", "PENDING_NEXT_LEVEL");
                result.put("approved", false);
                result.put("approvedBy", approverId);
                result.put("approvedByName", approverName);
                result.put("message", "Approved at Level " + nextLevel + ", pending Level " + (nextLevel + 1) + " approval");
                result.put("currentApprovalLevel", nextLevel);
                result.put("requiredApprovalLevels", requiredLevels);
                result.put("nextApprover", nextApprover);
                result.put("approvalChain", approvalChain);

                notifications.add("Approved at Level " + nextLevel + " by " + approverName);
                notifications.add("Escalated to " + nextApprover + " for Level " + (nextLevel + 1) + " approval");
            }
        } else {
            // Rejection
            result.put("leaveId", leaveId);
            result.put("status", "REJECTED");
            result.put("approved", false);
            result.put("approvedBy", approverId);
            result.put("approvedByName", approverName);
            result.put("rejectionReason", rejectionReason != null ? rejectionReason : "Operational requirements");
            result.put("rejectedAt", LocalDateTime.now().toString());
            result.put("rejectionLevel", currentLevel + 1);

            notifications.add("Leave rejected at Level " + (currentLevel + 1) + " by " + approverName);
            notifications.add("Employee notified via email");
        }

        // Metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("workflowType", "HEALTHCARE_MULTI_LEVEL");
        metadata.put("tenantId", "tenant_002");
        metadata.put("isClinicalDepartment", isClinical);
        metadata.put("daysRequested", daysRequested);
        metadata.put("processedAt", LocalDateTime.now().toString());
        metadata.put("notifications", notifications);
        result.put("metadata", metadata);

        log.info("HealthCare approval result for leave {}: status={}, level={}/{}",
                leaveId, result.get("status"), result.get("approvalLevel"), requiredLevels);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result
        ));
    }

    private String getLevelTitle(int level) {
        return switch (level) {
            case 1 -> "Direct Supervisor";
            case 2 -> "Department Head";
            case 3 -> "HR Committee";
            default -> "Approver Level " + level;
        };
    }

    private String getNextApprover(int level, String department) {
        return switch (level) {
            case 2 -> department + " Department Head";
            case 3 -> "HR Leave Committee";
            default -> "Unknown Approver";
        };
    }

    private boolean simulateCoverageCheck(Map<String, Object> context) {
        // Simulate checking if patient coverage is arranged
        log.info("Simulating coverage verification");
        return true; // Assume coverage is arranged
    }

    private boolean simulateStaffingCheck(String department, Map<String, Object> context) {
        // Simulate checking minimum staffing levels
        log.info("Simulating staffing level check for {}", department);
        return true; // Assume staffing is adequate
    }

    private Long getLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Long) return (Long) value;
        if (value instanceof Integer) return ((Integer) value).longValue();
        if (value instanceof String) return Long.parseLong((String) value);
        return null;
    }

    private Integer getInt(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Long) return ((Long) value).intValue();
        if (value instanceof String) return Integer.parseInt((String) value);
        return null;
    }
}

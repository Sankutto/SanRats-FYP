package com.sanrats.customizations.leave;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * TechCorp Leave Balance Customization.
 * 
 * Extension Point: leave.balance.calculation (REPLACE mode)
 * 
 * TechCorp implements Unlimited PTO policy:
 * - No fixed annual leave balance
 * - Tracks usage for analytics but doesn't limit
 * - Encourages minimum 15 days/year
 * - Red flags if usage < 10 days or > 35 days
 */
@RestController
@RequestMapping("/api/customizations/leave/balance")
@Slf4j
public class TechCorpBalanceController {

    // Simulated usage tracking (in real implementation, would use database)
    private static final Map<String, Integer> USAGE_TRACKER = new HashMap<>();

    /**
     * Calculate balance with Unlimited PTO policy.
     * Called by TABEPM SDK to completely replace default balance calculation.
     */
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> calculateBalance(@RequestBody Map<String, Object> request) {
        log.info("TechCorp balance calculation customization invoked");

        // Extract arguments: employeeId, leaveType, year
        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        
        Long employeeId = getLong(args, 0);
        String leaveType = (String) args.get(1);
        Integer year = getInt(args, 2);

        Map<String, Object> result = new HashMap<>();

        if ("ANNUAL".equals(leaveType)) {
            // Unlimited PTO for annual leave
            result = buildUnlimitedPtoBalance(employeeId, year);
        } else {
            // Standard balance for other leave types
            result = buildStandardBalance(employeeId, leaveType, year);
        }

        log.info("TechCorp balance calculation completed for employee {}: type={}, available={}",
                employeeId, leaveType, result.get("availableBalance"));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result
        ));
    }

    private Map<String, Object> buildUnlimitedPtoBalance(Long employeeId, Integer year) {
        String usageKey = employeeId + "-ANNUAL-" + year;
        int usedDays = USAGE_TRACKER.getOrDefault(usageKey, 0);

        Map<String, Object> balance = new HashMap<>();
        balance.put("id", null); // Virtual balance, not stored
        balance.put("employeeId", employeeId);
        balance.put("leaveType", "ANNUAL");
        balance.put("year", year);
        balance.put("entitledDays", 999); // Unlimited
        balance.put("usedDays", usedDays);
        balance.put("carriedOverDays", 0); // N/A for unlimited
        balance.put("pendingDays", 0);
        balance.put("availableBalance", 999 - usedDays);
        balance.put("totalEntitlement", 999);

        // TechCorp-specific metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("policyType", "UNLIMITED_PTO");
        metadata.put("recommendedMinimum", 15);
        metadata.put("currentUsage", usedDays);
        metadata.put("usageStatus", getUsageStatus(usedDays, year));
        metadata.put("calculatedAt", LocalDateTime.now().toString());
        metadata.put("tenantId", "tenant_001");

        // Usage recommendations
        List<String> recommendations = new ArrayList<>();
        if (usedDays < 5 && LocalDate.now().getMonthValue() > 6) {
            recommendations.add("You've only taken " + usedDays + " days off this year. Consider taking more time to recharge!");
        }
        if (usedDays >= 10 && usedDays < 15) {
            recommendations.add("You're on track with your PTO usage. Keep up the healthy work-life balance!");
        }
        metadata.put("recommendations", recommendations);

        balance.put("metadata", metadata);
        return balance;
    }

    private Map<String, Object> buildStandardBalance(Long employeeId, String leaveType, Integer year) {
        // Standard balance for non-ANNUAL leave types
        int entitledDays = switch (leaveType) {
            case "SICK" -> 15;
            case "PERSONAL" -> 5;
            case "BEREAVEMENT" -> 5;
            case "PARENTAL" -> 84; // 12 weeks
            default -> 10;
        };

        String usageKey = employeeId + "-" + leaveType + "-" + year;
        int usedDays = USAGE_TRACKER.getOrDefault(usageKey, 0);

        Map<String, Object> balance = new HashMap<>();
        balance.put("id", null);
        balance.put("employeeId", employeeId);
        balance.put("leaveType", leaveType);
        balance.put("year", year);
        balance.put("entitledDays", entitledDays);
        balance.put("usedDays", usedDays);
        balance.put("carriedOverDays", 0);
        balance.put("pendingDays", 0);
        balance.put("availableBalance", entitledDays - usedDays);
        balance.put("totalEntitlement", entitledDays);

        return balance;
    }

    private String getUsageStatus(int usedDays, int year) {
        int currentMonth = LocalDate.now().getMonthValue();
        double expectedUsage = (15.0 / 12) * currentMonth; // 15 days/year prorated

        if (usedDays < expectedUsage * 0.5) {
            return "LOW_USAGE";
        } else if (usedDays > 35) {
            return "HIGH_USAGE";
        } else {
            return "HEALTHY";
        }
    }

    private Long getLong(List<Object> args, int index) {
        if (args.size() <= index) return null;
        Object value = args.get(index);
        if (value instanceof Long) return (Long) value;
        if (value instanceof Integer) return ((Integer) value).longValue();
        if (value instanceof String) return Long.parseLong((String) value);
        return null;
    }

    private Integer getInt(List<Object> args, int index) {
        if (args.size() <= index) return null;
        Object value = args.get(index);
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Long) return ((Long) value).intValue();
        if (value instanceof String) return Integer.parseInt((String) value);
        return null;
    }

    /**
     * Track usage (called internally when leave is approved).
     */
    @PostMapping("/track-usage")
    public ResponseEntity<Map<String, Object>> trackUsage(@RequestBody Map<String, Object> request) {
        Long employeeId = getLong((List<Object>) List.of(request.get("employeeId")), 0);
        String leaveType = (String) request.get("leaveType");
        Integer year = getInt((List<Object>) List.of(request.get("year")), 0);
        Integer days = getInt((List<Object>) List.of(request.get("days")), 0);

        String usageKey = employeeId + "-" + leaveType + "-" + year;
        USAGE_TRACKER.merge(usageKey, days, Integer::sum);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "totalUsed", USAGE_TRACKER.get(usageKey)
        ));
    }
}

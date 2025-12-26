package com.sanrats.customizations.leave;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * HealthCare Inc Leave Balance Customization.
 * 
 * Extension Point: leave.balance.calculation (REPLACE mode)
 * 
 * HealthCare tenure-based accrual:
 * - 0-2 years: 15 days annual
 * - 2-5 years: 20 days annual
 * - 5-10 years: 25 days annual
 * - 10+ years: 30 days annual
 * 
 * Additional benefits:
 * - Sick leave: 12 days (all employees)
 * - Mental health days: 5 days (all employees)
 * - Carryover: Up to 10 days
 * - Sabbatical: 4 weeks after 7 years
 */
@RestController
@RequestMapping("/api/customizations/leave/balance")
@Slf4j
public class HealthCareBalanceController {

    // Simulated employee tenure data
    private static final Map<Long, LocalDate> EMPLOYEE_HIRE_DATES = Map.of(
            1L, LocalDate.of(2020, 1, 15),  // 4+ years
            2L, LocalDate.of(2023, 6, 1),   // ~1.5 years
            3L, LocalDate.of(2015, 3, 10),  // 9+ years
            4L, LocalDate.of(2010, 8, 20)   // 14+ years
    );

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> calculateBalance(@RequestBody Map<String, Object> request) {
        log.info("HealthCare balance calculation customization invoked");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");

        Long employeeId = getLong(args, 0);
        String leaveType = (String) args.get(1);
        Integer year = getInt(args, 2);

        // Calculate tenure
        LocalDate hireDate = EMPLOYEE_HIRE_DATES.getOrDefault(employeeId, LocalDate.now().minusYears(1));
        long tenureYears = ChronoUnit.YEARS.between(hireDate, LocalDate.now());

        Map<String, Object> result = new HashMap<>();

        int entitledDays = calculateEntitlement(leaveType, tenureYears);
        int usedDays = getUsedDays(employeeId, leaveType, year); // Simulated
        int carriedOver = getCarriedOverDays(employeeId, leaveType, year);

        result.put("id", null);
        result.put("employeeId", employeeId);
        result.put("leaveType", leaveType);
        result.put("year", year);
        result.put("entitledDays", entitledDays);
        result.put("usedDays", usedDays);
        result.put("carriedOverDays", carriedOver);
        result.put("pendingDays", 0);
        result.put("availableBalance", entitledDays + carriedOver - usedDays);
        result.put("totalEntitlement", entitledDays + carriedOver);

        // HealthCare-specific metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("tenureYears", tenureYears);
        metadata.put("tenureTier", getTenureTier(tenureYears));
        metadata.put("hireDate", hireDate.toString());
        metadata.put("accrualType", "TENURE_BASED");
        metadata.put("maxCarryover", 10);
        metadata.put("tenantId", "tenant_002");
        metadata.put("calculatedAt", LocalDateTime.now().toString());

        // Special benefits check
        List<Map<String, Object>> specialBenefits = new ArrayList<>();
        
        // Sabbatical eligibility (after 7 years)
        if (tenureYears >= 7) {
            boolean sabbaticalUsed = checkSabbaticalUsed(employeeId); // Simulated
            if (!sabbaticalUsed) {
                specialBenefits.add(Map.of(
                        "benefit", "SABBATICAL",
                        "eligible", true,
                        "days", 20,
                        "description", "4-week paid sabbatical available after 7 years of service"
                ));
            }
        }

        // Mental health days (additional to sick leave)
        if ("MENTAL_HEALTH".equals(leaveType) || "SICK".equals(leaveType)) {
            specialBenefits.add(Map.of(
                    "benefit", "MENTAL_HEALTH_DAYS",
                    "eligible", true,
                    "days", 5,
                    "description", "5 mental health days available per year (in addition to sick leave)"
            ));
        }

        metadata.put("specialBenefits", specialBenefits);
        
        // Next tier information
        if (tenureYears < 10) {
            int yearsToNextTier = (int) (tenureYears < 2 ? 2 - tenureYears :
                                        tenureYears < 5 ? 5 - tenureYears :
                                        10 - tenureYears);
            int nextTierDays = tenureYears < 2 ? 20 : tenureYears < 5 ? 25 : 30;
            metadata.put("nextTierIn", yearsToNextTier + " years");
            metadata.put("nextTierDays", nextTierDays);
        }

        result.put("metadata", metadata);

        log.info("HealthCare balance calculated for employee {}: tenure={} years, entitled={}, available={}",
                employeeId, tenureYears, entitledDays, result.get("availableBalance"));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result
        ));
    }

    private int calculateEntitlement(String leaveType, long tenureYears) {
        return switch (leaveType) {
            case "ANNUAL" -> {
                if (tenureYears < 2) yield 15;
                else if (tenureYears < 5) yield 20;
                else if (tenureYears < 10) yield 25;
                else yield 30;
            }
            case "SICK" -> 12;
            case "PERSONAL" -> 5;
            case "MENTAL_HEALTH" -> 5;
            case "BEREAVEMENT" -> 5;
            case "MATERNITY" -> 84; // 12 weeks
            case "PATERNITY" -> 28; // 4 weeks
            case "SABBATICAL" -> tenureYears >= 7 ? 20 : 0;
            default -> 10;
        };
    }

    private String getTenureTier(long tenureYears) {
        if (tenureYears < 2) return "TIER_1 (0-2 years)";
        if (tenureYears < 5) return "TIER_2 (2-5 years)";
        if (tenureYears < 10) return "TIER_3 (5-10 years)";
        return "TIER_4 (10+ years)";
    }

    private int getUsedDays(Long employeeId, String leaveType, Integer year) {
        // Simulated - in real implementation would query database
        return (int) (employeeId % 5); // Return 0-4 days used
    }

    private int getCarriedOverDays(Long employeeId, String leaveType, Integer year) {
        // Simulated carryover (max 10 days)
        if (!"ANNUAL".equals(leaveType)) return 0;
        return Math.min(5, (int) (employeeId % 6)); // 0-5 days carried over
    }

    private boolean checkSabbaticalUsed(Long employeeId) {
        // Simulated check
        return false; // Assume sabbatical not yet used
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
}

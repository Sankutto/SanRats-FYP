package com.sanrats.customizations.leave;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.*;

/**
 * ManufacturingCo Leave Eligibility Customization.
 * 
 * Extension Point: leave.eligibility.check (BEFORE mode)
 * 
 * Manufacturing-specific eligibility rules:
 * - Check production blackout periods
 * - Verify shift coverage availability
 * - Check plant shutdown periods (preferred leave)
 * - Validate minimum notice period (7 days for >3 day leave)
 */
@RestController
@RequestMapping("/api/customizations/leave/eligibility")
@Slf4j
public class ManufacturingEligibilityController {

    // Production blackout periods (high-demand periods)
    private static final List<BlackoutPeriod> BLACKOUT_PERIODS = List.of(
            new BlackoutPeriod(Month.DECEMBER, 15, Month.DECEMBER, 31, "Year-end production push"),
            new BlackoutPeriod(Month.MARCH, 20, Month.MARCH, 31, "Q1 closing inventory"),
            new BlackoutPeriod(Month.JUNE, 20, Month.JUNE, 30, "Q2 closing inventory"),
            new BlackoutPeriod(Month.SEPTEMBER, 20, Month.SEPTEMBER, 30, "Q3 closing inventory")
    );

    // Plant shutdown periods (encouraged leave)
    private static final List<ShutdownPeriod> SHUTDOWN_PERIODS = List.of(
            new ShutdownPeriod(Month.JULY, 1, Month.JULY, 7, "Summer maintenance shutdown"),
            new ShutdownPeriod(Month.DECEMBER, 24, Month.JANUARY, 2, "Winter holiday shutdown")
    );

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> checkEligibility(@RequestBody Map<String, Object> request) {
        log.info("ManufacturingCo eligibility check customization invoked");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");

        Long employeeId = getLong(args, 0);
        String leaveType = (String) args.get(1);
        Integer requestedDays = getInt(args, 2);

        // Get leave dates from context
        @SuppressWarnings("unchecked")
        Map<String, Object> context = (Map<String, Object>) request.getOrDefault("context", new HashMap<>());
        LocalDate startDate = parseDate((String) context.get("startDate"), LocalDate.now().plusDays(1));
        LocalDate endDate = parseDate((String) context.get("endDate"), startDate.plusDays(requestedDays - 1));

        Map<String, Object> result = new HashMap<>();
        List<String> reasons = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        boolean eligible = true;

        result.put("employeeId", employeeId);
        result.put("leaveType", leaveType);
        result.put("requestedDays", requestedDays);

        // Check 1: Blackout Period
        BlackoutPeriod conflictingBlackout = checkBlackoutPeriod(startDate, endDate);
        if (conflictingBlackout != null) {
            eligible = false;
            reasons.add("Leave dates conflict with production blackout period: " + conflictingBlackout.reason);
            reasons.add("Blackout period: " + conflictingBlackout.toString());
        }

        // Check 2: Minimum Notice Period
        long daysNotice = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), startDate);
        if (requestedDays > 3 && daysNotice < 7) {
            eligible = false;
            reasons.add("Leave requests >3 days require at least 7 days advance notice. Current notice: " + daysNotice + " days");
        } else if (requestedDays > 1 && daysNotice < 2) {
            eligible = false;
            reasons.add("Leave requests require at least 2 days advance notice. Current notice: " + daysNotice + " days");
        }

        // Check 3: Shift Coverage (simulated)
        boolean coverageAvailable = simulateShiftCoverageCheck(employeeId, startDate, endDate);
        if (!coverageAvailable) {
            eligible = false;
            reasons.add("No shift coverage available for requested dates. Please coordinate with Shift Supervisor.");
        }

        // Check 4: Plant Shutdown (preferred - warning only)
        ShutdownPeriod overlappingShutdown = checkShutdownPeriod(startDate, endDate);
        if (overlappingShutdown != null) {
            warnings.add("TIP: Your leave overlaps with plant shutdown period (" + overlappingShutdown.reason + "). This is encouraged!");
        }

        // Check 5: Weekend optimization warning
        if (startDate.getDayOfWeek() == DayOfWeek.MONDAY && endDate.getDayOfWeek() == DayOfWeek.FRIDAY) {
            warnings.add("Consider extending to include weekend for better rest");
        }

        // Check 6: Balance check (simulated)
        int availableBalance = simulateBalanceCheck(employeeId, leaveType);
        result.put("availableBalance", availableBalance);
        result.put("entitledDays", 20);
        result.put("usedDays", 20 - availableBalance);

        if (availableBalance < requestedDays && !"UNPAID".equals(leaveType)) {
            eligible = false;
            reasons.add("Insufficient balance. Available: " + availableBalance + ", Requested: " + requestedDays);
        }

        result.put("eligible", eligible);
        result.put("reasons", reasons);
        result.put("warnings", warnings);

        // Metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("tenantId", "tenant_003");
        metadata.put("checkType", "MANUFACTURING_PRODUCTION_AWARE");
        metadata.put("checkedAt", LocalDateTime.now().toString());
        metadata.put("startDate", startDate.toString());
        metadata.put("endDate", endDate.toString());
        metadata.put("daysNotice", daysNotice);
        metadata.put("isBlackoutPeriod", conflictingBlackout != null);
        metadata.put("isShutdownPeriod", overlappingShutdown != null);
        result.put("metadata", metadata);

        log.info("ManufacturingCo eligibility result: eligible={}, reasons={}", eligible, reasons.size());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result
        ));
    }

    private BlackoutPeriod checkBlackoutPeriod(LocalDate start, LocalDate end) {
        int year = start.getYear();
        for (BlackoutPeriod period : BLACKOUT_PERIODS) {
            LocalDate periodStart = LocalDate.of(year, period.startMonth, period.startDay);
            LocalDate periodEnd = LocalDate.of(year, period.endMonth, period.endDay);
            
            // Handle year boundary
            if (period.endMonth.getValue() < period.startMonth.getValue()) {
                periodEnd = periodEnd.plusYears(1);
            }

            if (!(end.isBefore(periodStart) || start.isAfter(periodEnd))) {
                return period;
            }
        }
        return null;
    }

    private ShutdownPeriod checkShutdownPeriod(LocalDate start, LocalDate end) {
        int year = start.getYear();
        for (ShutdownPeriod period : SHUTDOWN_PERIODS) {
            LocalDate periodStart = LocalDate.of(year, period.startMonth, period.startDay);
            LocalDate periodEnd = LocalDate.of(year, period.endMonth, period.endDay);
            
            if (period.endMonth.getValue() < period.startMonth.getValue()) {
                periodEnd = periodEnd.plusYears(1);
            }

            if (!(end.isBefore(periodStart) || start.isAfter(periodEnd))) {
                return period;
            }
        }
        return null;
    }

    private boolean simulateShiftCoverageCheck(Long employeeId, LocalDate start, LocalDate end) {
        // Simulate coverage availability
        log.info("Simulating shift coverage check for employee {} from {} to {}", employeeId, start, end);
        return true; // Assume coverage is available
    }

    private int simulateBalanceCheck(Long employeeId, String leaveType) {
        // Simulated balance
        return 15; // 15 days available
    }

    private LocalDate parseDate(String dateStr, LocalDate defaultDate) {
        if (dateStr == null) return defaultDate;
        try {
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            return defaultDate;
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

    private static class BlackoutPeriod {
        Month startMonth;
        int startDay;
        Month endMonth;
        int endDay;
        String reason;

        BlackoutPeriod(Month startMonth, int startDay, Month endMonth, int endDay, String reason) {
            this.startMonth = startMonth;
            this.startDay = startDay;
            this.endMonth = endMonth;
            this.endDay = endDay;
            this.reason = reason;
        }

        @Override
        public String toString() {
            return startMonth + " " + startDay + " - " + endMonth + " " + endDay;
        }
    }

    private static class ShutdownPeriod {
        Month startMonth;
        int startDay;
        Month endMonth;
        int endDay;
        String reason;

        ShutdownPeriod(Month startMonth, int startDay, Month endMonth, int endDay, String reason) {
            this.startMonth = startMonth;
            this.startDay = startDay;
            this.endMonth = endMonth;
            this.endDay = endDay;
            this.reason = reason;
        }
    }
}

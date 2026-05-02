package com.sanrats.customizations.payroll;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * ManufacturingCo Payroll Customization Controller.
 *
 * Provides tenant-specific payroll calculations for ManufacturingCo (tenant_003):
 * - Piece-rate salary component
 * - Safety bonus
 * - Complex overtime (2x weekends, 2.5x holidays)
 * - Union dues deductions
 */
@Slf4j
@RestController
@RequestMapping("/api/customizations/payroll")
public class ManufacturingPayrollController {

    // ========================================================================
    // Salary Calculation (REPLACE) - Piece-rate included
    // ========================================================================
    @PostMapping("/salary/execute")
    public ResponseEntity<?> calculateSalary(@RequestBody Map<String, Object> request) {
        log.info("Manufacturing payroll salary customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);
        String payPeriod = args.size() > 1 ? (String) args.get(1) : "unknown";

        // Manufacturing: Base salary + piece-rate production bonus
        double baseSalary = 4500.00;
        double pieceRateBonus = 1200.00; // Based on production output
        double hazardPay = 350.00; // Hazardous materials handling
        double grossSalary = baseSalary + pieceRateBonus + hazardPay;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("base_salary", baseSalary);
        result.put("gross_salary", grossSalary);
        result.put("pay_period", payPeriod);
        result.put("calculation_method", "MANUFACTURING_PIECE_RATE");

        Map<String, Double> components = new LinkedHashMap<>();
        components.put("base_salary", baseSalary);
        components.put("piece_rate_bonus", pieceRateBonus);
        components.put("hazard_pay", hazardPay);
        result.put("components", components);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "manufacturing_customization");
        metadata.put("tenantId", "tenant_003");
        metadata.put("unitsProduced", 480);
        metadata.put("pieceRate", 2.50);
        metadata.put("shiftType", "DAY");
        metadata.put("hazardLevel", "MODERATE");
        metadata.put("processedAt", LocalDateTime.now().toString());
        metadata.put("customizationVersion", "1.0.0");
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Bonus Calculation (REPLACE) - Safety bonus
    // ========================================================================
    @PostMapping("/bonus/execute")
    public ResponseEntity<?> calculateBonus(@RequestBody Map<String, Object> request) {
        log.info("Manufacturing payroll bonus customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);

        // Manufacturing: Safety record + production efficiency bonuses
        double safetyBonus = 800.00; // No incidents this quarter
        double efficiencyBonus = 600.00; // >95% production target
        double attendanceBonus = 200.00; // Perfect attendance
        double totalBonus = safetyBonus + efficiencyBonus + attendanceBonus;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("performance_bonus", efficiencyBonus);

        Map<String, Double> otherBonuses = new LinkedHashMap<>();
        otherBonuses.put("safety_bonus", safetyBonus);
        otherBonuses.put("attendance_bonus", attendanceBonus);
        result.put("other_bonuses", otherBonuses);

        result.put("total_bonus", totalBonus);
        result.put("bonus_type", "MANUFACTURING_SAFETY_EFFICIENCY");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "manufacturing_customization");
        metadata.put("tenantId", "tenant_003");
        metadata.put("safetyIncidents", 0);
        metadata.put("daysSinceLastIncident", 127);
        metadata.put("productionEfficiency", 97.5);
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Overtime Rules (REPLACE) - 2x weekends, 2.5x holidays
    // ========================================================================
    @PostMapping("/overtime/execute")
    public ResponseEntity<?> calculateOvertime(@RequestBody Map<String, Object> request) {
        log.info("Manufacturing payroll overtime customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);
        double hoursWorked = 88;
        if (args.size() > 1) {
            Object hw = args.get(1);
            if (hw instanceof Number) hoursWorked = ((Number) hw).doubleValue();
        }

        // Manufacturing: 1.5x weekdays, 2x weekends, 2.5x holidays
        double standardHours = 80;
        double totalOvertimeHours = Math.max(0, hoursWorked - standardHours);
        // Assume: 60% weekday OT, 30% weekend OT, 10% holiday OT
        double weekdayOT = totalOvertimeHours * 0.6;
        double weekendOT = totalOvertimeHours * 0.3;
        double holidayOT = totalOvertimeHours * 0.1;

        double hourlyRate = 4500.0 / 80; // ~$56.25/hr
        double overtimePay = (weekdayOT * hourlyRate * 1.5)
                           + (weekendOT * hourlyRate * 2.0)
                           + (holidayOT * hourlyRate * 2.5);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("standard_hours", standardHours);
        result.put("overtime_hours", totalOvertimeHours);
        result.put("overtime_rate", 1.5); // Base rate
        result.put("overtime_pay", Math.round(overtimePay * 100.0) / 100.0);
        result.put("calculation_method", "MANUFACTURING_TIERED_OT");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "manufacturing_customization");
        metadata.put("tenantId", "tenant_003");
        metadata.put("weekdayOvertimeHours", weekdayOT);
        metadata.put("weekendOvertimeHours", weekendOT);
        metadata.put("holidayOvertimeHours", holidayOT);
        metadata.put("weekdayRate", 1.5);
        metadata.put("weekendRate", 2.0);
        metadata.put("holidayRate", 2.5);
        metadata.put("unionAgreement", "CBA-2025-A");
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Deductions Calculation (BEFORE) - Union dues
    // ========================================================================
    @PostMapping("/deductions/execute")
    public ResponseEntity<?> calculateDeductions(@RequestBody Map<String, Object> request) {
        log.info("Manufacturing payroll deductions customization triggered");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", true);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "manufacturing_customization");
        metadata.put("tenantId", "tenant_003");
        metadata.put("additionalDeductions", Map.of(
            "union_dues", 175.00,
            "safety_equipment_fund", 50.00,
            "tool_allowance_deduction", 25.00,
            "health_insurance_premium", 280.00,
            "pension_contribution", 4.5  // 4.5% of gross
        ));
        metadata.put("unionLocal", "IAMAW-Local-1234");
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result, "skipDefault", false));
    }

    // ========================================================================
    // Utility methods
    // ========================================================================
    private Long getLong(List<Object> args, int index) {
        if (args == null || args.size() <= index) return null;
        Object value = args.get(index);
        if (value instanceof Long) return (Long) value;
        if (value instanceof Integer) return ((Integer) value).longValue();
        if (value instanceof String) return Long.parseLong((String) value);
        if (value instanceof Double) return ((Double) value).longValue();
        return null;
    }
}

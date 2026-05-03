package com.sanrats.customizations.payroll;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * HealthCare Inc Payroll Customization Controller.
 *
 * Provides tenant-specific payroll calculations for HealthCare Inc (tenant_002):
 * - Shift differential pay (+15% night shift)
 * - Patient satisfaction bonus
 * - Complex overtime rules (1.5x after 8hrs, 2x after 12hrs)
 * - Malpractice insurance deductions
 */
@Slf4j
@RestController
@RequestMapping("/api/customizations/payroll")
public class HealthCarePayrollController {

    // ========================================================================
    // Salary Calculation (REPLACE) - Shift differentials
    // ========================================================================
    @PostMapping("/salary/execute")
    public ResponseEntity<?> calculateSalary(@RequestBody Map<String, Object> request) {
        log.info("HealthCare payroll salary customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);
        String payPeriod = args.size() > 1 ? (String) args.get(1) : "unknown";

        // HealthCare: Base salary with shift differential
        double baseSalary = 6500.00;
        double shiftDifferential = baseSalary * 0.15; // 15% night shift premium
        double certificationPay = 300.00; // Medical certification premium
        double grossSalary = baseSalary + shiftDifferential + certificationPay;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("base_salary", baseSalary);
        result.put("gross_salary", grossSalary);
        result.put("pay_period", payPeriod);
        result.put("calculation_method", "HEALTHCARE_SHIFT_DIFFERENTIAL");

        Map<String, Double> components = new LinkedHashMap<>();
        components.put("base_salary", baseSalary);
        components.put("night_shift_differential", shiftDifferential);
        components.put("certification_pay", certificationPay);
        result.put("components", components);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "healthcare_customization");
        metadata.put("tenantId", "tenant_002");
        metadata.put("shiftType", "NIGHT");
        metadata.put("differentialRate", 0.15);
        metadata.put("hasCertification", true);
        metadata.put("processedAt", LocalDateTime.now().toString());
        metadata.put("customizationVersion", "1.0.0");
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Bonus Calculation (REPLACE) - Patient satisfaction
    // ========================================================================
    @PostMapping("/bonus/execute")
    public ResponseEntity<?> calculateBonus(@RequestBody Map<String, Object> request) {
        log.info("HealthCare payroll bonus customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);

        // HealthCare: Patient satisfaction + research bonuses
        double patientSatisfactionBonus = 1500.00;
        double researchBonus = 750.00;
        double continuingEducation = 200.00;
        double totalBonus = patientSatisfactionBonus + researchBonus + continuingEducation;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("performance_bonus", patientSatisfactionBonus);

        Map<String, Double> otherBonuses = new LinkedHashMap<>();
        otherBonuses.put("research_publication_bonus", researchBonus);
        otherBonuses.put("continuing_education_bonus", continuingEducation);
        result.put("other_bonuses", otherBonuses);

        result.put("total_bonus", totalBonus);
        result.put("bonus_type", "HEALTHCARE_PATIENT_SATISFACTION");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "healthcare_customization");
        metadata.put("tenantId", "tenant_002");
        metadata.put("patientSatisfactionScore", 4.7);
        metadata.put("researchPapersPublished", 2);
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Overtime Rules (REPLACE) - Complex medical rules
    // ========================================================================
    @PostMapping("/overtime/execute")
    public ResponseEntity<?> calculateOvertime(@RequestBody Map<String, Object> request) {
        log.info("HealthCare payroll overtime customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);
        double hoursWorked = 88; // Assume from args
        if (args.size() > 1) {
            Object hw = args.get(1);
            if (hw instanceof Number) hoursWorked = ((Number) hw).doubleValue();
        }

        // HealthCare: 1.5x after 8hrs/day (>80 bi-weekly), 2x after 12hrs/day (>96)
        double standardHours = 80;
        double regularOvertimeHours = Math.min(Math.max(0, hoursWorked - standardHours), 16);
        double doubleTimeHours = Math.max(0, hoursWorked - 96);
        if (doubleTimeHours > 0) {
            regularOvertimeHours = 16; // Cap regular OT at 16 hours
        }

        double hourlyRate = 6500.0 / 80; // ~$81.25/hr
        double overtimePay = (regularOvertimeHours * hourlyRate * 1.5)
                           + (doubleTimeHours * hourlyRate * 2.0);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("standard_hours", standardHours);
        result.put("overtime_hours", regularOvertimeHours + doubleTimeHours);
        result.put("overtime_rate", 1.5); // Primary rate
        result.put("overtime_pay", Math.round(overtimePay * 100.0) / 100.0);
        result.put("calculation_method", "HEALTHCARE_TIERED_OT");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "healthcare_customization");
        metadata.put("tenantId", "tenant_002");
        metadata.put("regularOvertimeHours", regularOvertimeHours);
        metadata.put("doubleTimeHours", doubleTimeHours);
        metadata.put("regularOvertimeRate", 1.5);
        metadata.put("doubleTimeRate", 2.0);
        metadata.put("note", "1.5x after 8hrs/day, 2x after 12hrs/day");
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Deductions Calculation (BEFORE) - Malpractice insurance
    // ========================================================================
    @PostMapping("/deductions/execute")
    public ResponseEntity<?> calculateDeductions(@RequestBody Map<String, Object> request) {
        log.info("HealthCare payroll deductions customization triggered");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", true);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "healthcare_customization");
        metadata.put("tenantId", "tenant_002");
        metadata.put("additionalDeductions", Map.of(
            "malpractice_insurance", 850.00,
            "professional_dues", 125.00,
            "continuing_education_fund", 100.00,
            "health_insurance_premium", 320.00,
            "retirement_403b", 5.0  // 5% of gross
        ));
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

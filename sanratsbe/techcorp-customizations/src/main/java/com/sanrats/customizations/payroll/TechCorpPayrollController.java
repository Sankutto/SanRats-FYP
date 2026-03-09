package com.sanrats.customizations.payroll;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * TechCorp Payroll Customization Controller.
 *
 * Provides tenant-specific payroll calculations for TechCorp (tenant_001):
 * - Stock option vesting in salary
 * - Performance + equity bonuses
 * - No overtime (exempt salaried employees)
 * - 401k matching deductions
 */
@Slf4j
@RestController
@RequestMapping("/api/customizations/payroll")
public class TechCorpPayrollController {

    // ========================================================================
    // Salary Calculation (REPLACE) - Include stock vesting
    // ========================================================================
    @PostMapping("/salary/execute")
    public ResponseEntity<?> calculateSalary(@RequestBody Map<String, Object> request) {
        log.info("TechCorp payroll salary customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        // args from payload: [employee_id, pay_period]
        Long employeeId = getLong(args, 0);
        String payPeriod = args.size() > 1 ? (String) args.get(1) : "unknown";

        // TechCorp includes stock option vesting in total compensation
        double baseSalary = 8500.00; // Higher tech salary
        double stockVesting = 2500.00; // Monthly stock vesting value
        double signingBonusAmortized = 416.67; // $5000/12 months signing bonus
        double grossSalary = baseSalary + stockVesting + signingBonusAmortized;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("base_salary", baseSalary);
        result.put("gross_salary", grossSalary);
        result.put("pay_period", payPeriod);
        result.put("calculation_method", "TECHCORP_TOTAL_COMPENSATION");

        Map<String, Double> components = new LinkedHashMap<>();
        components.put("base_salary", baseSalary);
        components.put("stock_vesting", stockVesting);
        components.put("signing_bonus_amortized", signingBonusAmortized);
        result.put("components", components);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "techcorp_customization");
        metadata.put("tenantId", "tenant_001");
        metadata.put("policyType", "TOTAL_COMPENSATION");
        metadata.put("includesEquity", true);
        metadata.put("vestingSchedule", "4_YEAR_MONTHLY");
        metadata.put("processedAt", LocalDateTime.now().toString());
        metadata.put("customizationVersion", "1.0.0");
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Bonus Calculation (REPLACE) - Performance + equity bonus
    // ========================================================================
    @PostMapping("/bonus/execute")
    public ResponseEntity<?> calculateBonus(@RequestBody Map<String, Object> request) {
        log.info("TechCorp payroll bonus customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);

        // TechCorp: Quarterly performance bonus + RSU grants
        double performanceBonus = 3000.00; // Quarterly performance
        double spotBonus = 500.00; // Innovation/spot bonus
        double totalBonus = performanceBonus + spotBonus;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("performance_bonus", performanceBonus);

        Map<String, Double> otherBonuses = new LinkedHashMap<>();
        otherBonuses.put("spot_bonus", spotBonus);
        otherBonuses.put("referral_bonus", 0.0);
        result.put("other_bonuses", otherBonuses);

        result.put("total_bonus", totalBonus);
        result.put("bonus_type", "TECHCORP_PERFORMANCE_EQUITY");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "techcorp_customization");
        metadata.put("tenantId", "tenant_001");
        metadata.put("quarterlyReview", true);
        metadata.put("performanceRating", "EXCEEDS_EXPECTATIONS");
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Overtime Rules (REPLACE) - No overtime for exempt employees
    // ========================================================================
    @PostMapping("/overtime/execute")
    public ResponseEntity<?> calculateOvertime(@RequestBody Map<String, Object> request) {
        log.info("TechCorp payroll overtime customization triggered");

        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        Long employeeId = getLong(args, 0);

        // TechCorp: All employees are exempt (salaried) - no overtime
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee_id", employeeId);
        result.put("standard_hours", 80);
        result.put("overtime_hours", 0.0);
        result.put("overtime_rate", 0.0);
        result.put("overtime_pay", 0.0);
        result.put("calculation_method", "TECHCORP_EXEMPT");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "techcorp_customization");
        metadata.put("tenantId", "tenant_001");
        metadata.put("employeeType", "EXEMPT_SALARIED");
        metadata.put("note", "TechCorp employees are exempt from overtime - flexible work hours");
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        return ResponseEntity.ok(Map.of("success", true, "result", result));
    }

    // ========================================================================
    // Deductions Calculation (BEFORE) - 401k matching
    // ========================================================================
    @PostMapping("/deductions/execute")
    public ResponseEntity<?> calculateDeductions(@RequestBody Map<String, Object> request) {
        log.info("TechCorp payroll deductions customization triggered");

        // BEFORE mode: customization validates/modifies but doesn't replace
        // Return success with skipDefault=false to let default deductions run
        // The customization adds 401k info as context for the default calculation

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", true);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "techcorp_customization");
        metadata.put("tenantId", "tenant_001");
        metadata.put("additionalDeductions", Map.of(
            "401k_employee_contribution", 6.0,  // 6% of gross
            "401k_employer_match", 6.0,          // 100% match up to 6%
            "espp_contribution", 10.0,           // Employee stock purchase 10%
            "health_insurance_premium", 250.00,
            "dental_insurance", 45.00,
            "vision_insurance", 15.00
        ));
        metadata.put("processedAt", LocalDateTime.now().toString());
        result.put("metadata", metadata);

        // skipDefault = false means the default deduction logic will still run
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

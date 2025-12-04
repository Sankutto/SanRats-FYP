package com.sanrats.payroll.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePayrollRequest {

    private LocalDate payPeriodStart;

    private LocalDate payPeriodEnd;

    private BigDecimal baseSalary;

    private BigDecimal deductions;

    private BigDecimal bonuses;

    private String status; // PENDING, PROCESSED, PAID, CANCELLED

    private LocalDateTime paidAt;

    private Map<String, Object> metadata;
}
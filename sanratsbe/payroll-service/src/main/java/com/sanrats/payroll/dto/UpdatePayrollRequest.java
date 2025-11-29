package com.sanrats.payroll.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdatePayrollRequest {

    private BigDecimal baseSalary;
    private BigDecimal deductions;
    private String metadata;
}

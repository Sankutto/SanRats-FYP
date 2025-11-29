package com.sanrats.payroll.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreatePayrollRequest {

    @NotNull
    private Long employeeId;

    private BigDecimal baseSalary;
    private BigDecimal deductions;
    private String metadata;
}

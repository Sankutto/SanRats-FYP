package com.sanrats.payroll.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;

@Entity
@Table(name = "payroll")
@Data
public class Payroll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long employeeId;

    private BigDecimal baseSalary;

    private BigDecimal deductions;

    private BigDecimal netSalary;

    @Column(columnDefinition = "TEXT")
    private String metadata;
}

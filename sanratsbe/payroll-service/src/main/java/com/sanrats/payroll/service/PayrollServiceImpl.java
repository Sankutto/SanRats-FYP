package com.sanrats.payroll.service;

import com.sanrats.payroll.dto.CreatePayrollRequest;
import com.sanrats.payroll.dto.PayrollDTO;
import com.sanrats.payroll.dto.UpdatePayrollRequest;
import com.sanrats.payroll.entity.Payroll;
import com.sanrats.payroll.exception.ResourceNotFoundException;
import com.sanrats.payroll.repository.PayrollRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class PayrollServiceImpl implements PayrollService {

    private final PayrollRepository repo;

    public PayrollServiceImpl(PayrollRepository repo) {
        this.repo = repo;
    }

    @Override
    public PayrollDTO create(CreatePayrollRequest req) {
        Payroll payroll = new Payroll();
        payroll.setEmployeeId(req.getEmployeeId());
        payroll.setPayPeriodStart(req.getPayPeriodStart());
        payroll.setPayPeriodEnd(req.getPayPeriodEnd());
        payroll.setBaseSalary(req.getBaseSalary());
        payroll.setDeductions(req.getDeductions() != null ? req.getDeductions() : BigDecimal.ZERO);
        payroll.setBonuses(req.getBonuses() != null ? req.getBonuses() : BigDecimal.ZERO);
        payroll.setStatus(req.getStatus() != null ? req.getStatus() : "PENDING");
        payroll.setMetadata(req.getMetadata());

        // Calculate net pay: baseSalary + bonuses - deductions
        payroll.setNetPay(calculateNetPay(
                payroll.getBaseSalary(),
                payroll.getBonuses(),
                payroll.getDeductions()
        ));

        Payroll saved = repo.save(payroll);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PayrollDTO getById(Long id) {
        Payroll payroll = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found: " + id));
        return toDto(payroll);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PayrollDTO> listAll() {
        return repo.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PayrollDTO> getByEmployeeId(Long employeeId) {
        return repo.findByEmployeeId(employeeId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public PayrollDTO update(Long id, UpdatePayrollRequest req) {
        Payroll payroll = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found: " + id));

        if (req.getPayPeriodStart() != null) {
            payroll.setPayPeriodStart(req.getPayPeriodStart());
        }
        if (req.getPayPeriodEnd() != null) {
            payroll.setPayPeriodEnd(req.getPayPeriodEnd());
        }
        if (req.getBaseSalary() != null) {
            payroll.setBaseSalary(req.getBaseSalary());
        }
        if (req.getDeductions() != null) {
            payroll.setDeductions(req.getDeductions());
        }
        if (req.getBonuses() != null) {
            payroll.setBonuses(req.getBonuses());
        }
        if (req.getStatus() != null) {
            payroll.setStatus(req.getStatus());
            // Auto-set paidAt when status changes to PAID
            if ("PAID".equals(req.getStatus()) && payroll.getPaidAt() == null) {
                payroll.setPaidAt(LocalDateTime.now());
            }
        }
        if (req.getPaidAt() != null) {
            payroll.setPaidAt(req.getPaidAt());
        }
        if (req.getMetadata() != null) {
            payroll.setMetadata(req.getMetadata());
        }

        // Recalculate net pay
        payroll.setNetPay(calculateNetPay(
                payroll.getBaseSalary(),
                payroll.getBonuses(),
                payroll.getDeductions()
        ));

        Payroll saved = repo.save(payroll);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Payroll payroll = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found: " + id));
        repo.delete(payroll);
    }

    /**
     * Calculate net pay: baseSalary + bonuses - deductions
     */
    private BigDecimal calculateNetPay(BigDecimal baseSalary, BigDecimal bonuses, BigDecimal deductions) {
        BigDecimal base = baseSalary != null ? baseSalary : BigDecimal.ZERO;
        BigDecimal bonus = bonuses != null ? bonuses : BigDecimal.ZERO;
        BigDecimal ded = deductions != null ? deductions : BigDecimal.ZERO;
        return base.add(bonus).subtract(ded);
    }

    private PayrollDTO toDto(Payroll entity) {
        return PayrollDTO.builder()
                .id(entity.getId())
                .employeeId(entity.getEmployeeId())
                .payPeriodStart(entity.getPayPeriodStart())
                .payPeriodEnd(entity.getPayPeriodEnd())
                .baseSalary(entity.getBaseSalary())
                .deductions(entity.getDeductions())
                .bonuses(entity.getBonuses())
                .netPay(entity.getNetPay())
                .status(entity.getStatus())
                .paidAt(entity.getPaidAt())
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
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
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class PayrollServiceImpl implements PayrollService {

    private final PayrollRepository repo;

    public PayrollServiceImpl(PayrollRepository repo) {
        this.repo = repo;
    }

    private BigDecimal calculateNet(BigDecimal base, BigDecimal ded) {
        if (base == null)
            base = BigDecimal.ZERO;
        if (ded == null)
            ded = BigDecimal.ZERO;
        return base.subtract(ded);
    }

    @Override
    public PayrollDTO create(CreatePayrollRequest req) {
        Payroll p = new Payroll();
        p.setEmployeeId(req.getEmployeeId());
        p.setBaseSalary(req.getBaseSalary());
        p.setDeductions(req.getDeductions());
        p.setNetSalary(calculateNet(req.getBaseSalary(), req.getDeductions()));
        p.setMetadata(req.getMetadata());

        Payroll saved = repo.save(p);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PayrollDTO getById(Long id) {
        Payroll p = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found: " + id));
        return toDto(p);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PayrollDTO> listAll() {
        return repo.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public PayrollDTO update(Long id, UpdatePayrollRequest req) {
        Payroll p = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found: " + id));

        if (req.getBaseSalary() != null) {
            p.setBaseSalary(req.getBaseSalary());
        }
        if (req.getDeductions() != null) {
            p.setDeductions(req.getDeductions());
        }
        if (req.getMetadata() != null) {
            p.setMetadata(req.getMetadata());
        }

        p.setNetSalary(calculateNet(p.getBaseSalary(), p.getDeductions()));

        Payroll saved = repo.save(p);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Payroll p = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found: " + id));
        repo.delete(p);
    }

    private PayrollDTO toDto(Payroll p) {
        return new PayrollDTO(
                p.getId(),
                p.getEmployeeId(),
                p.getBaseSalary(),
                p.getDeductions(),
                p.getNetSalary(),
                p.getMetadata());
    }
}

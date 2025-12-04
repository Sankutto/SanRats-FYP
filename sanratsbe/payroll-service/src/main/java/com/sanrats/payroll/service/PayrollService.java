package com.sanrats.payroll.service;

import com.sanrats.payroll.dto.CreatePayrollRequest;
import com.sanrats.payroll.dto.PayrollDTO;
import com.sanrats.payroll.dto.UpdatePayrollRequest;

import java.util.List;

public interface PayrollService {

    PayrollDTO create(CreatePayrollRequest req);

    PayrollDTO getById(Long id);

    List<PayrollDTO> listAll();

    List<PayrollDTO> getByEmployeeId(Long employeeId);

    PayrollDTO update(Long id, UpdatePayrollRequest req);

    void delete(Long id);
}
package com.sanrats.employee.service;

import com.sanrats.employee.dto.*;
import com.sanrats.employee.entity.Employee;

import java.util.List;

/**
 * Employee Service Interface.
 * 
 * Extension Points:
 * - employee.validation.rules (BEFORE mode) - validateEmployee()
 * - employee.onboarding.workflow (AFTER mode) - onboardEmployee()
 */
public interface EmployeeService {

    // ==================== CRUD Operations ====================

    EmployeeDTO create(CreateEmployeeRequest req);

    EmployeeDTO getById(Long id);

    List<EmployeeDTO> listAll();

    EmployeeDTO update(Long id, UpdateEmployeeRequest req);

    void delete(Long id);

    // ==================== Extension Point Methods ====================

    /**
     * Validate employee creation request.
     * Extension Point: employee.validation.rules (BEFORE mode)
     */
    ValidationResult validateEmployee(CreateEmployeeRequest request);

    /**
     * Perform onboarding tasks after employee is created.
     * Extension Point: employee.onboarding.workflow (AFTER mode)
     */
    OnboardingResult onboardEmployee(Employee employee);

    // ==================== Additional Methods ====================

    EmployeeDTO getByEmail(String email);

    boolean existsByEmail(String email);
}
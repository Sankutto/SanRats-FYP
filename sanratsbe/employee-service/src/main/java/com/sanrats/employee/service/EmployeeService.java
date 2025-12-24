package com.sanrats.employee.service;

import com.sanrats.employee.dto.*;
import com.sanrats.employee.entity.Employee;

import java.util.List;

/**
 * Employee Service Interface.
 * 
 * This service provides employee management operations with extension points
 * for tenant-specific customizations.
 */
public interface EmployeeService {

    // ==================== CRUD Operations ====================

    /**
     * Create a new employee.
     * This method orchestrates validation and onboarding.
     */
    EmployeeDTO create(CreateEmployeeRequest req);

    /**
     * Get employee by ID.
     */
    EmployeeDTO getById(Long id);

    /**
     * List all employees for current tenant.
     */
    List<EmployeeDTO> listAll();

    /**
     * Update employee details.
     */
    EmployeeDTO update(Long id, UpdateEmployeeRequest req);

    /**
     * Delete employee.
     */
    void delete(Long id);

    // ==================== Extension Point Methods ====================

    /**
     * Validate employee creation request.
     * 
     * Extension Point: employee.validation.rules (BEFORE mode)
     * 
     * Default behavior:
     * - Check email format
     * - Check required fields (fullName, email, department)
     * - Check email uniqueness
     * - Apply tenant-specific validation rules from configuration
     * 
     * Customization can:
     * - Add additional validation rules (e.g., domain-specific email validation)
     * - Check against external systems
     * - Apply industry-specific compliance rules
     * 
     * @param request The employee creation request to validate
     * @return ValidationResult with validation status and any errors
     */
    ValidationResult validateEmployee(CreateEmployeeRequest request);

    /**
     * Perform onboarding tasks after employee is created.
     * 
     * Extension Point: employee.onboarding.workflow (AFTER mode)
     * 
     * Default behavior:
     * - Generate employee ID based on tenant configuration
     * - Set probation end date based on configuration
     * - Log onboarding event
     * - Initialize employee status
     * 
     * Customization can:
     * - Send welcome emails
     * - Create accounts in external systems (Slack, GitHub, etc.)
     * - Trigger HR workflows
     * - Notify managers
     * 
     * @param employee The newly created employee entity
     * @return OnboardingResult with status and any actions taken
     */
    OnboardingResult onboardEmployee(Employee employee);

    /**
     * Get employee by email.
     */
    EmployeeDTO getByEmail(String email);

    /**
     * Check if employee exists by email.
     */
    boolean existsByEmail(String email);
}

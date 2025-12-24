package com.sanrats.employee.service;

import com.sanrats.employee.dto.*;
import com.sanrats.employee.entity.Employee;
import com.sanrats.employee.exception.ResourceNotFoundException;
import com.sanrats.employee.exception.ValidationException;
import com.sanrats.employee.repository.EmployeeRepository;
import com.sanrats.tabepm.sdk.service.TenantConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Employee Service Implementation.
 * 
 * This service uses TenantConfigurationService to read tenant-specific
 * configuration values for validation rules, onboarding settings, etc.
 * 
 * Extension Points:
 * - employee.validation.rules (BEFORE mode) - validateEmployee()
 * - employee.onboarding.workflow (AFTER mode) - onboardEmployee()
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository repo;
    private final TenantConfigurationService configService;

    // Email regex pattern for validation
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    // ==================== CRUD Operations ====================

    @Override
    public EmployeeDTO create(CreateEmployeeRequest req) {
        log.info("Creating employee with email: {}", req.getEmail());

        // Step 1: Validate the request
        ValidationResult validationResult = validateEmployee(req);
        if (!validationResult.isValid()) {
            String errorMsg = validationResult.getErrors().stream()
                    .map(e -> e.getField() + ": " + e.getMessage())
                    .collect(Collectors.joining(", "));
            throw new ValidationException("Validation failed: " + errorMsg);
        }

        // Use the validated/transformed request
        CreateEmployeeRequest validatedReq = validationResult.getValidatedRequest() != null
                ? validationResult.getValidatedRequest()
                : req;

        // Step 2: Create the employee entity
        Employee employee = new Employee();
        employee.setFullName(validatedReq.getFullName());
        employee.setEmail(validatedReq.getEmail());
        employee.setDepartment(validatedReq.getDepartment());
        employee.setMetadata(validatedReq.getMetadata());
        employee.setHireDate(LocalDate.now());
        employee.setStatus("ACTIVE");

        // Save the employee
        Employee saved = repo.save(employee);
        log.info("Employee saved with ID: {}", saved.getId());

        // Step 3: Perform onboarding
        OnboardingResult onboardingResult = onboardEmployee(saved);
        log.info("Onboarding completed for employee {}: success={}",
                saved.getId(), onboardingResult.isSuccess());

        // Update employee with onboarding results if needed
        if (onboardingResult.getEmployeeCode() != null) {
            // Store employee code in metadata
            if (saved.getMetadata() == null) {
                saved.setMetadata(new java.util.HashMap<>());
            }
            saved.getMetadata().put("employeeCode", onboardingResult.getEmployeeCode());
            saved.getMetadata().put("probationEndDate",
                    onboardingResult.getProbationEndDate() != null
                            ? onboardingResult.getProbationEndDate().toString()
                            : null);
            saved = repo.save(saved);
        }

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeDTO getById(Long id) {
        Employee employee = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        return toDto(employee);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmployeeDTO> listAll() {
        return repo.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public EmployeeDTO update(Long id, UpdateEmployeeRequest req) {
        Employee employee = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));

        if (req.getFullName() != null) {
            employee.setFullName(req.getFullName());
        }
        if (req.getEmail() != null) {
            // Validate email if being updated
            if (!EMAIL_PATTERN.matcher(req.getEmail()).matches()) {
                throw new ValidationException("Invalid email format");
            }
            // Check uniqueness if email changed
            if (!req.getEmail().equals(employee.getEmail()) && repo.existsByEmail(req.getEmail())) {
                throw new ValidationException("Email already exists: " + req.getEmail());
            }
            employee.setEmail(req.getEmail());
        }
        if (req.getDepartment() != null) {
            employee.setDepartment(req.getDepartment());
        }
        if (req.getMetadata() != null) {
            employee.setMetadata(req.getMetadata());
        }

        Employee saved = repo.save(employee);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Employee employee = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        repo.delete(employee);
        log.info("Deleted employee with ID: {}", id);
    }

    // ==================== Extension Point Methods ====================

    /**
     * Validate employee creation request.
     * 
     * This method will be wrapped by @ExtensionPoint in Phase 5.
     * Extension Point: employee.validation.rules (BEFORE mode)
     * 
     * Uses tenant configurations:
     * - employee.require_manager: Whether manager is required
     * - employee.require_department: Whether department is required
     */
    @Override
    public ValidationResult validateEmployee(CreateEmployeeRequest request) {
        log.debug("Validating employee request: {}", request.getEmail());

        ValidationResult result = new ValidationResult();
        result.setValid(true);
        result.setValidatedRequest(request);

        // Get tenant-specific configurations
        boolean requireDepartment = configService.getBoolConfig("employee.require_department", true);
        boolean requireManager = configService.getBoolConfig("employee.require_manager", false);

        log.debug("Tenant config - requireDepartment: {}, requireManager: {}",
                requireDepartment, requireManager);

        // Validate full name
        if (request.getFullName() == null || request.getFullName().trim().isEmpty()) {
            result.addError("fullName", "Full name is required");
        } else if (request.getFullName().length() < 2) {
            result.addError("fullName", "Full name must be at least 2 characters");
        } else if (request.getFullName().length() > 255) {
            result.addError("fullName", "Full name must not exceed 255 characters");
        }

        // Validate email
        if (request.getEmail() == null || request.getEmail().trim().isEmpty()) {
            result.addError("email", "Email is required");
        } else if (!EMAIL_PATTERN.matcher(request.getEmail()).matches()) {
            result.addError("email", "Invalid email format");
        } else if (repo.existsByEmail(request.getEmail())) {
            result.addError("email", "Email already exists: " + request.getEmail());
        }

        // Validate department (based on config)
        if (requireDepartment) {
            if (request.getDepartment() == null || request.getDepartment().trim().isEmpty()) {
                result.addError("department", "Department is required");
            }
        }

        // Validate manager (based on config) - would need managerId field
        // This is a placeholder for future enhancement
        if (requireManager) {
            // Check if manager is provided in metadata
            if (request.getMetadata() == null ||
                    !request.getMetadata().containsKey("managerId")) {
                result.addWarning("Manager ID not provided - consider adding a manager");
            }
        }

        // Add validation metadata
        result.addMetadata("validatedAt", LocalDateTime.now().toString());
        result.addMetadata("tenantId", configService.getCurrentTenantId());

        if (result.hasErrors()) {
            log.warn("Validation failed for employee request: {} errors", result.getErrors().size());
        } else {
            log.debug("Validation passed for employee: {}", request.getEmail());
        }

        return result;
    }

    /**
     * Perform onboarding tasks after employee creation.
     * 
     * This method will be wrapped by @ExtensionPoint in Phase 5.
     * Extension Point: employee.onboarding.workflow (AFTER mode)
     * 
     * Uses tenant configurations:
     * - employee.probation_days: Number of probation days (default: 90)
     * - employee.auto_generate_id: Whether to auto-generate employee ID (default:
     * true)
     * - employee.id_prefix: Prefix for employee ID (default: EMP)
     * - employee.id_length: Length of numeric part of ID (default: 5)
     */
    @Override
    public OnboardingResult onboardEmployee(Employee employee) {
        log.info("Starting onboarding for employee ID: {}", employee.getId());

        OnboardingResult result = OnboardingResult.success(employee.getId());

        // Get tenant-specific configurations
        int probationDays = configService.getIntConfig("employee.probation_days", 90);
        boolean autoGenerateId = configService.getBoolConfig("employee.auto_generate_id", true);
        String idPrefix = configService.getConfig("employee.id_prefix", "EMP");
        int idLength = configService.getIntConfig("employee.id_length", 5);

        log.debug("Tenant config - probationDays: {}, autoGenerateId: {}, idPrefix: {}, idLength: {}",
                probationDays, autoGenerateId, idPrefix, idLength);

        // Action 1: Calculate probation end date
        LocalDate probationEndDate = employee.getHireDate() != null
                ? employee.getHireDate().plusDays(probationDays)
                : LocalDate.now().plusDays(probationDays);
        result.setProbationEndDate(probationEndDate);
        result.addAction("PROBATION_SETUP", "COMPLETED",
                "Probation end date set to " + probationEndDate + " (" + probationDays + " days)");

        // Action 2: Generate employee code
        if (autoGenerateId) {
            String employeeCode = generateEmployeeCode(idPrefix, employee.getId(), idLength);
            result.setEmployeeCode(employeeCode);
            result.addAction("EMPLOYEE_CODE_GENERATION", "COMPLETED",
                    "Generated employee code: " + employeeCode);
        } else {
            result.addAction("EMPLOYEE_CODE_GENERATION", "SKIPPED",
                    "Auto-generation disabled for this tenant");
        }

        // Action 3: Log onboarding event (default action)
        log.info("ONBOARDING EVENT: Employee {} ({}) has been onboarded. " +
                "Probation ends: {}, Employee Code: {}",
                employee.getFullName(),
                employee.getEmail(),
                probationEndDate,
                result.getEmployeeCode());
        result.addAction("AUDIT_LOG", "COMPLETED",
                "Onboarding event logged to system");

        // Action 4: Initialize status (default action)
        result.addAction("STATUS_INITIALIZATION", "COMPLETED",
                "Employee status set to ACTIVE");

        // Add metadata
        result.addMetadata("tenantId", configService.getCurrentTenantId());
        result.addMetadata("hireDate", employee.getHireDate() != null
                ? employee.getHireDate().toString()
                : LocalDate.now().toString());

        result.setCompletedAt(LocalDateTime.now());

        log.info("Onboarding completed for employee {} with {} actions",
                employee.getId(), result.getActions().size());

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeDTO getByEmail(String email) {
        Employee employee = repo.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with email: " + email));
        return toDto(employee);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return repo.existsByEmail(email);
    }

    // ==================== Helper Methods ====================

    /**
     * Generate employee code based on tenant configuration.
     * Format: PREFIX-NNNNN (e.g., TECH-00001, HC-00002)
     */
    private String generateEmployeeCode(String prefix, Long employeeId, int numericLength) {
        String format = "%s-%0" + numericLength + "d";
        return String.format(format, prefix, employeeId);
    }

    private EmployeeDTO toDto(Employee entity) {
        return EmployeeDTO.builder()
                .id(entity.getId())
                .fullName(entity.getFullName())
                .email(entity.getEmail())
                .department(entity.getDepartment())
                .position(entity.getPosition())
                .hireDate(entity.getHireDate())
                .status(entity.getStatus())
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

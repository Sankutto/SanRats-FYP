package com.sanrats.employee.service;

import com.sanrats.employee.dto.*;
import com.sanrats.employee.entity.Employee;
import com.sanrats.employee.exception.ResourceNotFoundException;
import com.sanrats.employee.exception.ValidationException;
import com.sanrats.employee.repository.EmployeeRepository;
import com.sanrats.tabepm.sdk.annotation.ExecutionMode;
import com.sanrats.tabepm.sdk.annotation.ExtensionPoint;
import com.sanrats.tabepm.sdk.annotation.FallbackPolicy;
import com.sanrats.tabepm.sdk.service.TenantConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Employee Service Implementation with Extension Points.
 * 
 * This service uses the TABEPM SDK's @ExtensionPoint annotation to enable
 * tenant-specific customizations via AOP interception.
 * 
 * Extension Points:
 * - employee.validation.rules (BEFORE mode) - Customization can modify/validate
 * input
 * - employee.onboarding.workflow (AFTER mode) - Customization can perform
 * post-actions
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository repo;
    private final TenantConfigurationService configService;

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    // ==================== CRUD Operations ====================

    @Override
    public EmployeeDTO create(CreateEmployeeRequest req) {
        log.info("Creating employee with email: {}", req.getEmail());

        // Step 1: Validate (BEFORE extension point will intercept this)
        ValidationResult validationResult = validateEmployee(req);
        if (!validationResult.isValid()) {
            String errorMsg = validationResult.getErrors().stream()
                    .map(e -> e.getField() + ": " + e.getMessage())
                    .collect(Collectors.joining(", "));
            throw new ValidationException("Validation failed: " + errorMsg);
        }

        CreateEmployeeRequest validatedReq = validationResult.getValidatedRequest() != null
                ? validationResult.getValidatedRequest()
                : req;

        // Step 2: Create entity
        Employee employee = new Employee();
        employee.setFullName(validatedReq.getFullName());
        employee.setEmail(validatedReq.getEmail());
        employee.setDepartment(validatedReq.getDepartment());
        employee.setMetadata(validatedReq.getMetadata());
        employee.setHireDate(LocalDate.now());
        employee.setStatus("ACTIVE");

        Employee saved = repo.save(employee);
        log.info("Employee saved with ID: {}", saved.getId());

        // Step 3: Onboard (AFTER extension point will intercept this)
        OnboardingResult onboardingResult = onboardEmployee(saved);
        log.info("Onboarding completed for employee {}: success={}",
                saved.getId(), onboardingResult.isSuccess());

        // Update with onboarding results
        if (onboardingResult.getEmployeeCode() != null) {
            if (saved.getMetadata() == null) {
                saved.setMetadata(new HashMap<>());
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
            if (!EMAIL_PATTERN.matcher(req.getEmail()).matches()) {
                throw new ValidationException("Invalid email format");
            }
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
     * EXTENSION POINT: employee.validation.rules
     * MODE: BEFORE - Customization receives the request and can modify/validate it
     * 
     * Flow with customization:
     * 1. SDK intercepts this method call
     * 2. SDK calls customization service with the CreateEmployeeRequest
     * 3. Customization returns ValidationResult (with modified request or errors)
     * 4. If customization succeeds, its result is returned (original method skipped
     * for BEFORE)
     * 5. If customization fails/unavailable with USE_DEFAULT, original method
     * executes
     * 
     * Tenant customizations can:
     * - Add additional validation rules (e.g., TechCorp requires GitHub username)
     * - Validate against external systems
     * - Transform/enrich the request
     */
    @Override
    @ExtensionPoint(key = "employee.validation.rules", mode = ExecutionMode.BEFORE, fallbackPolicy = FallbackPolicy.USE_DEFAULT)
    public ValidationResult validateEmployee(CreateEmployeeRequest request) {
        log.debug("Executing DEFAULT validation for employee: {}", request.getEmail());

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

        // Validate department (config-driven)
        if (requireDepartment) {
            if (request.getDepartment() == null || request.getDepartment().trim().isEmpty()) {
                result.addError("department", "Department is required");
            }
        }

        // Validate manager (config-driven)
        if (requireManager) {
            if (request.getMetadata() == null ||
                    !request.getMetadata().containsKey("managerId")) {
                result.addWarning("Manager ID not provided - consider adding a manager");
            }
        }

        // Add metadata
        result.addMetadata("validatedAt", LocalDateTime.now().toString());
        result.addMetadata("tenantId", configService.getCurrentTenantId());
        result.addMetadata("validationType", "DEFAULT");

        if (result.hasErrors()) {
            log.warn("DEFAULT validation failed for employee request: {} errors", result.getErrors().size());
        } else {
            log.debug("DEFAULT validation passed for employee: {}", request.getEmail());
        }

        return result;
    }

    /**
     * Perform onboarding tasks after employee creation.
     * 
     * EXTENSION POINT: employee.onboarding.workflow
     * MODE: AFTER - Original method executes first, then customization receives the
     * result
     * 
     * Flow with customization:
     * 1. This method executes first (default onboarding)
     * 2. SDK intercepts the result (OnboardingResult)
     * 3. SDK calls customization service with the OnboardingResult
     * 4. Customization can add actions, trigger workflows, etc.
     * 5. Customization's result becomes the final result
     * 
     * Tenant customizations can:
     * - Create accounts in external systems (Slack, GitHub, JIRA)
     * - Send welcome emails
     * - Trigger HR workflows
     * - Notify managers
     * - Schedule orientation meetings
     */
    @Override
    @ExtensionPoint(key = "employee.onboarding.workflow", mode = ExecutionMode.AFTER, fallbackPolicy = FallbackPolicy.USE_DEFAULT)
    public OnboardingResult onboardEmployee(Employee employee) {
        log.info("Executing DEFAULT onboarding for employee ID: {}", employee.getId());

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

        // Action 3: Log onboarding event
        log.info("ONBOARDING EVENT: Employee {} ({}) has been onboarded. " +
                "Probation ends: {}, Employee Code: {}",
                employee.getFullName(),
                employee.getEmail(),
                probationEndDate,
                result.getEmployeeCode());
        result.addAction("AUDIT_LOG", "COMPLETED",
                "Onboarding event logged to system");

        // Action 4: Initialize status
        result.addAction("STATUS_INITIALIZATION", "COMPLETED",
                "Employee status set to ACTIVE");

        // Add metadata
        result.addMetadata("tenantId", configService.getCurrentTenantId());
        result.addMetadata("onboardingType", "DEFAULT");
        result.addMetadata("hireDate", employee.getHireDate() != null
                ? employee.getHireDate().toString()
                : LocalDate.now().toString());

        result.setCompletedAt(LocalDateTime.now());

        log.info("DEFAULT onboarding completed for employee {} with {} actions",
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
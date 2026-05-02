# Before System Context Document

## HR/Payroll Management System - If-Else Based Multi-Tenant Customization

**Purpose:** This document provides complete context for building a "before system" that demonstrates the traditional approach to multi-tenant customization using if-else conditional branching within core service methods. This system serves as a comparison baseline against the TABEPM (Tenant-Aware Backend Extension Point Management) architecture.

**Research Context:** This is part of a four-component research project proving that runtime extension point-based customization architecture is superior to hard-coded conditional logic for multi-tenant SaaS applications.

---

## TABLE OF CONTENTS

1. [System Overview](#1-system-overview)
2. [Multi-Tenancy Architecture](#2-multi-tenancy-architecture)
3. [Tenant Profiles & Customization Requirements](#3-tenant-profiles--customization-requirements)
4. [Core Services & Entities](#4-core-services--entities)
5. [If-Else Customization Pattern](#5-if-else-customization-pattern)
6. [Detailed Customization Logic Per Service](#6-detailed-customization-logic-per-service)
7. [Database Schema](#7-database-schema)
8. [API Specifications](#8-api-specifications)
9. [Technology Stack](#9-technology-stack)
10. [Project Structure](#10-project-structure)
11. [Implementation Guidelines](#11-implementation-guidelines)

---

## 1. SYSTEM OVERVIEW

### What This System Does

This is an HR/Payroll Management System serving multiple tenant organizations. Each tenant has different business rules, policies, and workflows for:
- Employee validation and onboarding
- Leave balance calculation and approval
- Attendance tracking
- Payroll processing

### The "Before" Approach - If-Else Customization

In this system, all tenant-specific business logic is embedded directly within the core service methods using conditional statements (if-else/switch blocks) based on the current tenant ID.

**Example Pattern:**
```java
public ValidationResult validateEmployee(CreateEmployeeRequest request) {
    String tenantId = TenantContext.getTenantId();

    if ("tenant_001".equals(tenantId)) {
        // TechCorp-specific validation
        return validateTechCorpEmployee(request);
    } else if ("tenant_002".equals(tenantId)) {
        // HealthCare-specific validation
        return validateHealthCareEmployee(request);
    } else if ("tenant_003".equals(tenantId)) {
        // ManufacturingCo-specific validation
        return validateManufacturingEmployee(request);
    } else {
        // Default validation
        return validateDefaultEmployee(request);
    }
}
```

### Problems This Demonstrates

This approach intentionally demonstrates the problems of conditional customization:

1. **Code Bloat:** Service classes become enormous with tenant-specific branches
2. **Tight Coupling:** Core services directly depend on tenant-specific logic
3. **Testing Complexity:** Every tenant branch requires separate test cases
4. **Deployment Risk:** Changes for one tenant risk breaking others
5. **Scalability Issues:** Adding new tenants requires code changes and redeployment
6. **Maintenance Overhead:** Developers must understand all tenant variations
7. **No Runtime Flexibility:** Cannot add/modify customizations without code changes

---

## 2. MULTI-TENANCY ARCHITECTURE

### Schema-Based Isolation

The system uses PostgreSQL schema-based multi-tenancy:
- One database instance
- One schema per tenant (tenant_001, tenant_002, tenant_003)
- Shared connection pool with schema switching
- Complete data isolation between tenants

### Tenant Context Management

#### TenantContext (ThreadLocal Storage)
```java
public class TenantContext {
    private static final ThreadLocal<String> currentTenant = new ThreadLocal<>();
    private static final ThreadLocal<String> currentUserId = new ThreadLocal<>();
    private static final ThreadLocal<String> currentRequestId = new ThreadLocal<>();

    public static void setTenantId(String tenantId) {
        currentTenant.set(tenantId);
    }

    public static String getTenantId() {
        return currentTenant.get();
    }

    public static void clear() {
        currentTenant.remove();
        currentUserId.remove();
        currentRequestId.remove();
    }
}
```

#### TenantInterceptor (HTTP Header Extraction)
Extracts tenant information from HTTP headers at request start:
- **X-Tenant-ID** (required): Tenant identifier
- **X-User-ID** (optional): Current user
- **X-Request-ID** (optional): Request correlation ID

```java
@Component
public class TenantInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String tenantId = request.getHeader("X-Tenant-ID");
        if (tenantId == null || tenantId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return false;
        }
        TenantContext.setTenantId(tenantId);
        TenantContext.setUserId(request.getHeader("X-User-ID"));
        TenantContext.setRequestId(request.getHeader("X-Request-ID"));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        TenantContext.clear();
    }
}
```

#### Schema Switching (Hibernate Multi-Tenancy)

**TenantConnectionProvider:**
```java
public class TenantConnectionProvider implements MultiTenantConnectionProvider {

    @Override
    public Connection getConnection(String tenantIdentifier) throws SQLException {
        Connection connection = dataSource.getConnection();
        connection.createStatement().execute("SET search_path TO " + tenantIdentifier);
        return connection;
    }

    @Override
    public void releaseConnection(String tenantIdentifier, Connection connection) throws SQLException {
        connection.createStatement().execute("SET search_path TO public");
        connection.close();
    }
}
```

---

## 3. TENANT PROFILES & CUSTOMIZATION REQUIREMENTS

### Tenant 001: TechCorp (Technology Company)

**Industry:** Software/Technology
**Size:** ~500 employees
**Schema:** tenant_001

#### Employee Validation Rules
1. Email MUST be @techcorp.com domain
2. GitHub username is REQUIRED for all employees
3. GitHub username format: alphanumeric with hyphens, 1-39 characters
4. Department MUST be one of: Engineering, Product, Design, DevOps, QA, Security, Data Science
5. Check against employee directory for duplicate names (simulated)
6. Security department employees get background check warning

#### Employee Onboarding Actions
1. Create GitHub organization account with department-based team access
2. Create Slack account with auto-generated handle and department channel membership
3. Create JIRA account with project access
4. Send welcome email via SendGrid (simulated)
5. Schedule tech orientation for next weekday at 10 AM via Google Meet
6. For Engineering department: Assign mentor from senior engineers pool
7. Request MacBook Pro M3 provisioning from IT

#### Leave Balance Calculation - UNLIMITED PTO Policy
- ANNUAL leave: 999 days (unlimited PTO - company trusts employees)
- SICK leave: 15 days (standard)
- PERSONAL leave: 5 days
- BEREAVEMENT leave: 5 days
- Track usage for analytics even though unlimited
- Flag employees with < 5 days usage as LOW_USAGE
- Flag employees with > 35 days usage as HIGH_USAGE
- Recommend minimum 15 days annual usage

#### Leave Approval Workflow
- Single manager approval for < 5 days
- Manager + HR approval for >= 5 days
- Check for project deadline conflicts
- Verify backup coverage assigned
- Slack notification to team channel

---

### Tenant 002: HealthCare Inc (Healthcare Provider)

**Industry:** Healthcare
**Size:** ~2000 employees
**Schema:** tenant_002

#### Employee Validation Rules
1. HIPAA training acknowledgment is REQUIRED for ALL employees
2. Medical license is REQUIRED for clinical departments: Nursing, Physicians, Surgery, Emergency, ICU, Pediatrics, Radiology
3. License must be verified against state medical board (simulated API)
4. License expiry must be > 90 days in future
5. Background check status must be: CLEARED, PENDING (with warning), or FAILED (reject)
6. Emergency contact information is REQUIRED
7. Email should be @healthcare-inc.com domain (warning if not)

#### Employee Onboarding Actions
1. Verify HIPAA training completion date
2. For clinical staff: Schedule credential verification
3. Create hospital badge request with photo
4. Schedule mandatory orientation (in-person for clinical, virtual for admin)
5. Assign department supervisor
6. Create electronic health record (EHR) system access (role-based)
7. For clinical: Schedule certification renewal reminders

#### Leave Balance Calculation - TENURE-BASED ACCRUAL
Base annual leave by years of service:
- 0-2 years: 15 days
- 2-5 years: 20 days
- 5-10 years: 25 days
- 10+ years: 30 days

Additional benefits:
- SICK leave: 12 days (all employees)
- MENTAL_HEALTH days: 5 days (wellness initiative)
- BEREAVEMENT: 5 days
- Carryover: Maximum 10 days to next year
- Sabbatical: 4 weeks after 7 years of service

Track:
- Current tenure tier
- Days until next tier
- Carryover balance

#### Leave Approval Workflow - COMMITTEE APPROVAL
- Single shift manager for 1-2 days
- Department head for 3-5 days
- HR committee for > 5 days
- Medical director approval for clinical staff >= 3 days
- Check staffing coverage requirements (minimum staff per shift)
- 4-week advance notice required for > 3 days

---

### Tenant 003: ManufacturingCo (Manufacturing Company)

**Industry:** Manufacturing
**Size:** ~3000 employees
**Schema:** tenant_003

#### Employee Validation Rules
1. Shift assignment is REQUIRED: DAY, SWING, NIGHT, or ROTATING
2. Safety certification is REQUIRED for floor departments: Assembly, Welding, QC, Packaging, Maintenance, Logistics
3. Equipment training must be completed (list of required certifications per department)
4. Union membership status must be recorded (UNION, NON_UNION, EXEMPT)
5. Emergency contact is REQUIRED (safety requirement)
6. Steel-toe boots acknowledgment for floor workers
7. Email can be @manufacturing-co.com or personal (many floor workers don't have company email)

#### Employee Onboarding Actions
1. Issue safety equipment (hard hat, safety glasses, boots if floor worker)
2. Schedule safety orientation (mandatory in-person for floor, virtual for office)
3. For union members: Submit union paperwork
4. Create time clock badge
5. Assign locker if floor worker
6. Schedule equipment training based on department
7. For supervisors: Management training enrollment

#### Leave Balance Calculation - SHIFT-BASED
Base by shift type:
- DAY shift: 18 days annual
- SWING shift: 20 days annual (shift differential)
- NIGHT shift: 22 days annual (night differential)
- ROTATING shift: 20 days annual

Additional:
- SICK leave: 10 days
- PERSONAL leave: 3 days
- Union members: Additional 2 days (union negotiated)
- Overtime conversion: Can convert overtime hours to PTO at 1.5:1 ratio

#### Leave Eligibility & Approval - PRODUCTION SCHEDULE BASED
Pre-approval checks:
- Check production schedule for blackout periods
- Verify shift coverage (minimum workers per line)
- Check if critical skills are covered
- Union employees: Check contract provisions

Approval workflow:
- Shift supervisor for 1-2 days
- Production manager for 3-5 days
- Plant manager for > 5 days
- 2-week notice required during production peaks
- Holiday weeks: First-come-first-served with seniority preference

---

## 4. CORE SERVICES & ENTITIES

### Employee Service

#### Employee Entity
```java
@Entity
@Table(name = "employees")
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column
    private String department;

    @Column
    private String position;

    @Column(name = "hire_date")
    private LocalDate hireDate;

    @Column
    @Enumerated(EnumType.STRING)
    private EmployeeStatus status = EmployeeStatus.ACTIVE;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

public enum EmployeeStatus {
    ACTIVE, INACTIVE, ON_LEAVE, TERMINATED
}
```

#### Employee DTOs
```java
public record CreateEmployeeRequest(
    String fullName,
    String email,
    String department,
    String position,
    LocalDate hireDate,
    Map<String, Object> metadata
) {}

public record UpdateEmployeeRequest(
    String fullName,
    String email,
    String department,
    String position,
    EmployeeStatus status,
    Map<String, Object> metadata
) {}

public record EmployeeDTO(
    UUID id,
    String fullName,
    String email,
    String department,
    String position,
    LocalDate hireDate,
    EmployeeStatus status,
    Map<String, Object> metadata,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}

public record ValidationResult(
    boolean valid,
    List<String> errors,
    List<String> warnings,
    Map<String, Object> enrichedData
) {}

public record OnboardingResult(
    UUID employeeId,
    List<OnboardingAction> actions,
    Map<String, Object> metadata
) {}

public record OnboardingAction(
    String actionType,
    String description,
    String status,
    Map<String, Object> details
) {}
```

#### Employee Service Interface
```java
public interface EmployeeService {
    EmployeeDTO create(CreateEmployeeRequest request);
    EmployeeDTO getById(UUID id);
    List<EmployeeDTO> listAll();
    EmployeeDTO update(UUID id, UpdateEmployeeRequest request);
    void delete(UUID id);

    // Customization points (will have if-else branches)
    ValidationResult validateEmployee(CreateEmployeeRequest request);
    OnboardingResult onboardEmployee(Employee employee);
}
```

---

### Leave Service

#### Leave Entity
```java
@Entity
@Table(name = "leaves")
public class Leave {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "leave_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private LeaveType leaveType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column
    private String reason;

    @Column
    @Enumerated(EnumType.STRING)
    private LeaveStatus status = LeaveStatus.PENDING;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

public enum LeaveType {
    ANNUAL, SICK, PERSONAL, BEREAVEMENT, MATERNITY, PATERNITY, MENTAL_HEALTH, UNPAID
}

public enum LeaveStatus {
    PENDING, APPROVED, REJECTED, CANCELLED
}
```

#### LeaveBalance Entity
```java
@Entity
@Table(name = "leave_balance")
public class LeaveBalance {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "leave_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private LeaveType leaveType;

    @Column(nullable = false)
    private Integer year;

    @Column(name = "entitled_days")
    private Integer entitledDays = 0;

    @Column(name = "used_days")
    private Integer usedDays = 0;

    @Column(name = "carried_over_days")
    private Integer carriedOverDays = 0;

    @Column(name = "pending_days")
    private Integer pendingDays = 0;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Calculated field
    public Integer getAvailableDays() {
        return entitledDays + carriedOverDays - usedDays - pendingDays;
    }
}
```

#### Leave DTOs
```java
public record CreateLeaveRequest(
    UUID employeeId,
    LeaveType leaveType,
    LocalDate startDate,
    LocalDate endDate,
    String reason,
    Map<String, Object> metadata
) {}

public record UpdateLeaveRequest(
    LocalDate startDate,
    LocalDate endDate,
    String reason,
    LeaveStatus status,
    Map<String, Object> metadata
) {}

public record LeaveDTO(
    UUID id,
    UUID employeeId,
    LeaveType leaveType,
    LocalDate startDate,
    LocalDate endDate,
    String reason,
    LeaveStatus status,
    UUID approvedBy,
    LocalDateTime approvedAt,
    Map<String, Object> metadata,
    LocalDateTime createdAt
) {}

public record LeaveBalanceDTO(
    UUID id,
    UUID employeeId,
    LeaveType leaveType,
    Integer year,
    Integer entitledDays,
    Integer usedDays,
    Integer carriedOverDays,
    Integer pendingDays,
    Integer availableDays,
    Map<String, Object> metadata
) {}

public record LeaveApprovalRequest(
    UUID leaveId,
    UUID approverId,
    boolean approved,
    String comments
) {}

public record LeaveApprovalResponse(
    UUID leaveId,
    LeaveStatus newStatus,
    UUID approvedBy,
    LocalDateTime approvedAt,
    String comments,
    List<String> notifications
) {}

public record LeaveEligibilityResponse(
    boolean eligible,
    List<String> reasons,
    List<String> warnings,
    Map<String, Object> metadata
) {}
```

#### Leave Service Interface
```java
public interface LeaveService {
    LeaveDTO create(CreateLeaveRequest request);
    LeaveDTO getById(UUID id);
    List<LeaveDTO> listAll();
    List<LeaveDTO> getByEmployeeId(UUID employeeId);
    LeaveDTO update(UUID id, UpdateLeaveRequest request);
    void delete(UUID id);

    // Balance management
    LeaveBalanceDTO calculateBalance(UUID employeeId, LeaveType leaveType);
    List<LeaveBalanceDTO> getBalances(UUID employeeId);
    void initializeBalances(UUID employeeId, LocalDate hireDate);

    // Customization points (will have if-else branches)
    LeaveBalanceDTO calculateLeaveBalance(UUID employeeId, LeaveType leaveType);
    LeaveApprovalResponse processApproval(LeaveApprovalRequest request);
    LeaveEligibilityResponse checkEligibility(UUID employeeId, CreateLeaveRequest request);
}
```

---

### Attendance Service

#### Attendance Entity
```java
@Entity
@Table(name = "attendance")
public class Attendance {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "check_in_time")
    private LocalTime checkInTime;

    @Column(name = "check_out_time")
    private LocalTime checkOutTime;

    @Column
    @Enumerated(EnumType.STRING)
    private AttendanceStatus status = AttendanceStatus.PRESENT;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Calculated field
    public Double getWorkedHours() {
        if (checkInTime != null && checkOutTime != null) {
            return java.time.Duration.between(checkInTime, checkOutTime).toMinutes() / 60.0;
        }
        return 0.0;
    }
}

public enum AttendanceStatus {
    PRESENT, ABSENT, LATE, HALF_DAY, ON_LEAVE, REMOTE
}
```

#### Attendance DTOs
```java
public record CreateAttendanceRequest(
    UUID employeeId,
    LocalDate date,
    LocalTime checkInTime,
    LocalTime checkOutTime,
    AttendanceStatus status,
    Map<String, Object> metadata
) {}

public record UpdateAttendanceRequest(
    LocalTime checkInTime,
    LocalTime checkOutTime,
    AttendanceStatus status,
    Map<String, Object> metadata
) {}

public record AttendanceDTO(
    UUID id,
    UUID employeeId,
    LocalDate date,
    LocalTime checkInTime,
    LocalTime checkOutTime,
    AttendanceStatus status,
    Double workedHours,
    Map<String, Object> metadata,
    LocalDateTime createdAt
) {}
```

#### Attendance Service Interface
```java
public interface AttendanceService {
    AttendanceDTO create(CreateAttendanceRequest request);
    AttendanceDTO getById(UUID id);
    List<AttendanceDTO> listAll();
    List<AttendanceDTO> getByEmployeeId(UUID employeeId);
    List<AttendanceDTO> getByDateRange(UUID employeeId, LocalDate startDate, LocalDate endDate);
    AttendanceDTO update(UUID id, UpdateAttendanceRequest request);
    void delete(UUID id);

    // Check in/out operations
    AttendanceDTO checkIn(UUID employeeId);
    AttendanceDTO checkOut(UUID employeeId);
}
```

---

### Payroll Service

#### Payroll Entity
```java
@Entity
@Table(name = "payroll")
public class Payroll {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "pay_period_start", nullable = false)
    private LocalDate payPeriodStart;

    @Column(name = "pay_period_end", nullable = false)
    private LocalDate payPeriodEnd;

    @Column(name = "base_salary", nullable = false)
    private BigDecimal baseSalary;

    @Column
    private BigDecimal deductions = BigDecimal.ZERO;

    @Column
    private BigDecimal bonuses = BigDecimal.ZERO;

    @Column(name = "net_pay")
    private BigDecimal netPay;

    @Column
    @Enumerated(EnumType.STRING)
    private PayrollStatus status = PayrollStatus.PENDING;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void calculateNetPay() {
        this.netPay = baseSalary.add(bonuses).subtract(deductions);
    }
}

public enum PayrollStatus {
    PENDING, PROCESSED, PAID, CANCELLED
}
```

#### Payroll DTOs
```java
public record CreatePayrollRequest(
    UUID employeeId,
    LocalDate payPeriodStart,
    LocalDate payPeriodEnd,
    BigDecimal baseSalary,
    BigDecimal deductions,
    BigDecimal bonuses,
    Map<String, Object> metadata
) {}

public record UpdatePayrollRequest(
    BigDecimal baseSalary,
    BigDecimal deductions,
    BigDecimal bonuses,
    PayrollStatus status,
    Map<String, Object> metadata
) {}

public record PayrollDTO(
    UUID id,
    UUID employeeId,
    LocalDate payPeriodStart,
    LocalDate payPeriodEnd,
    BigDecimal baseSalary,
    BigDecimal deductions,
    BigDecimal bonuses,
    BigDecimal netPay,
    PayrollStatus status,
    LocalDateTime paidAt,
    Map<String, Object> metadata,
    LocalDateTime createdAt
) {}
```

#### Payroll Service Interface
```java
public interface PayrollService {
    PayrollDTO create(CreatePayrollRequest request);
    PayrollDTO getById(UUID id);
    List<PayrollDTO> listAll();
    List<PayrollDTO> getByEmployeeId(UUID employeeId);
    PayrollDTO update(UUID id, UpdatePayrollRequest request);
    void delete(UUID id);

    PayrollDTO processPayroll(UUID id);
    PayrollDTO markAsPaid(UUID id);
}
```

---

## 5. IF-ELSE CUSTOMIZATION PATTERN

### The Pattern Structure

Every method that requires tenant-specific customization will follow this structure:

```java
public ReturnType methodName(Parameters params) {
    String tenantId = TenantContext.getTenantId();

    // Tenant-specific branching
    if ("tenant_001".equals(tenantId)) {
        return tenant001Logic(params);
    } else if ("tenant_002".equals(tenantId)) {
        return tenant002Logic(params);
    } else if ("tenant_003".equals(tenantId)) {
        return tenant003Logic(params);
    }

    // Default logic
    return defaultLogic(params);
}

// Each tenant gets its own private method
private ReturnType tenant001Logic(Parameters params) {
    // TechCorp-specific implementation
}

private ReturnType tenant002Logic(Parameters params) {
    // HealthCare-specific implementation
}

private ReturnType tenant003Logic(Parameters params) {
    // ManufacturingCo-specific implementation
}

private ReturnType defaultLogic(Parameters params) {
    // Default implementation for unknown tenants
}
```

### Constants for Tenant IDs

```java
public class TenantConstants {
    public static final String TECHCORP = "tenant_001";
    public static final String HEALTHCARE = "tenant_002";
    public static final String MANUFACTURING = "tenant_003";

    // TechCorp departments
    public static final Set<String> TECHCORP_DEPARTMENTS = Set.of(
        "Engineering", "Product", "Design", "DevOps", "QA", "Security", "Data Science"
    );

    // HealthCare clinical departments
    public static final Set<String> HEALTHCARE_CLINICAL_DEPARTMENTS = Set.of(
        "Nursing", "Physicians", "Surgery", "Emergency", "ICU", "Pediatrics", "Radiology"
    );

    // Manufacturing floor departments
    public static final Set<String> MANUFACTURING_FLOOR_DEPARTMENTS = Set.of(
        "Assembly", "Welding", "QC", "Packaging", "Maintenance", "Logistics"
    );

    // Shift types for ManufacturingCo
    public static final Set<String> VALID_SHIFTS = Set.of(
        "DAY", "SWING", "NIGHT", "ROTATING"
    );
}
```

---

## 6. DETAILED CUSTOMIZATION LOGIC PER SERVICE

### 6.1 Employee Service - validateEmployee()

```java
@Service
public class EmployeeServiceImpl implements EmployeeService {

    public ValidationResult validateEmployee(CreateEmployeeRequest request) {
        String tenantId = TenantContext.getTenantId();

        if (TenantConstants.TECHCORP.equals(tenantId)) {
            return validateTechCorpEmployee(request);
        } else if (TenantConstants.HEALTHCARE.equals(tenantId)) {
            return validateHealthCareEmployee(request);
        } else if (TenantConstants.MANUFACTURING.equals(tenantId)) {
            return validateManufacturingEmployee(request);
        }

        return validateDefaultEmployee(request);
    }

    // ========== TECHCORP VALIDATION ==========
    private ValidationResult validateTechCorpEmployee(CreateEmployeeRequest request) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Object> enrichedData = new HashMap<>(request.metadata() != null ? request.metadata() : Map.of());

        // Rule 1: Email must be @techcorp.com
        if (request.email() == null || !request.email().endsWith("@techcorp.com")) {
            errors.add("Email must be a @techcorp.com address");
        }

        // Rule 2: GitHub username required
        Object githubUsername = enrichedData.get("githubUsername");
        if (githubUsername == null || githubUsername.toString().isEmpty()) {
            errors.add("GitHub username is required for TechCorp employees");
        } else {
            // Validate GitHub username format
            String github = githubUsername.toString();
            if (!github.matches("^[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,37}[a-zA-Z0-9])?$")) {
                errors.add("Invalid GitHub username format");
            }
        }

        // Rule 3: Department must be valid
        if (!TenantConstants.TECHCORP_DEPARTMENTS.contains(request.department())) {
            errors.add("Department must be one of: " + String.join(", ", TenantConstants.TECHCORP_DEPARTMENTS));
        }

        // Rule 4: Check employee directory for duplicates (simulated)
        if (checkTechCorpEmployeeDirectory(request.fullName())) {
            warnings.add("An employee with similar name exists in the directory");
        }

        // Rule 5: Security department warning
        if ("Security".equals(request.department())) {
            warnings.add("Security department employees require additional background check");
            enrichedData.put("requiresBackgroundCheck", true);
        }

        // Enrich with TechCorp-specific defaults
        enrichedData.put("slackHandle", generateSlackHandle(request.fullName()));
        enrichedData.put("techStack", "pending_assignment");

        return new ValidationResult(errors.isEmpty(), errors, warnings, enrichedData);
    }

    // ========== HEALTHCARE VALIDATION ==========
    private ValidationResult validateHealthCareEmployee(CreateEmployeeRequest request) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Object> enrichedData = new HashMap<>(request.metadata() != null ? request.metadata() : Map.of());

        // Rule 1: HIPAA training required
        Object hipaaTraining = enrichedData.get("hipaaTrainingCompleted");
        if (hipaaTraining == null || !Boolean.TRUE.equals(hipaaTraining)) {
            errors.add("HIPAA training acknowledgment is required");
        }

        // Rule 2: Medical license for clinical departments
        if (TenantConstants.HEALTHCARE_CLINICAL_DEPARTMENTS.contains(request.department())) {
            Object licenseNumber = enrichedData.get("medicalLicenseNumber");
            if (licenseNumber == null || licenseNumber.toString().isEmpty()) {
                errors.add("Medical license is required for clinical department employees");
            } else {
                // Verify license (simulated)
                LicenseVerificationResult verification = verifyMedicalLicense(licenseNumber.toString());
                if (!verification.valid()) {
                    errors.add("Medical license verification failed: " + verification.reason());
                } else if (verification.expiryDays() < 90) {
                    warnings.add("Medical license expires in " + verification.expiryDays() + " days");
                }
                enrichedData.put("licenseVerified", verification.valid());
                enrichedData.put("licenseExpiryDate", verification.expiryDate());
            }
        }

        // Rule 3: Background check status
        Object bgCheck = enrichedData.get("backgroundCheckStatus");
        if (bgCheck == null) {
            errors.add("Background check status is required");
        } else if ("FAILED".equals(bgCheck.toString())) {
            errors.add("Cannot hire employee with failed background check");
        } else if ("PENDING".equals(bgCheck.toString())) {
            warnings.add("Background check is still pending");
        }

        // Rule 4: Emergency contact required
        Object emergencyContact = enrichedData.get("emergencyContact");
        if (emergencyContact == null) {
            errors.add("Emergency contact information is required");
        }

        // Rule 5: Email domain warning
        if (request.email() != null && !request.email().endsWith("@healthcare-inc.com")) {
            warnings.add("Non-standard email domain. Expected @healthcare-inc.com");
        }

        // Enrich with HealthCare-specific data
        enrichedData.put("complianceStatus", "PENDING_REVIEW");
        enrichedData.put("credentialingRequired", TenantConstants.HEALTHCARE_CLINICAL_DEPARTMENTS.contains(request.department()));

        return new ValidationResult(errors.isEmpty(), errors, warnings, enrichedData);
    }

    // ========== MANUFACTURING VALIDATION ==========
    private ValidationResult validateManufacturingEmployee(CreateEmployeeRequest request) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Object> enrichedData = new HashMap<>(request.metadata() != null ? request.metadata() : Map.of());

        boolean isFloorWorker = TenantConstants.MANUFACTURING_FLOOR_DEPARTMENTS.contains(request.department());

        // Rule 1: Shift assignment required
        Object shift = enrichedData.get("shiftAssignment");
        if (shift == null || !TenantConstants.VALID_SHIFTS.contains(shift.toString())) {
            errors.add("Valid shift assignment is required: " + String.join(", ", TenantConstants.VALID_SHIFTS));
        }

        // Rule 2: Safety certification for floor workers
        if (isFloorWorker) {
            Object safetyCert = enrichedData.get("safetyCertification");
            if (safetyCert == null || !Boolean.TRUE.equals(safetyCert)) {
                errors.add("Safety certification is required for floor department employees");
            }

            // Equipment training verification
            Object equipmentTraining = enrichedData.get("equipmentTrainingCompleted");
            if (equipmentTraining == null || !Boolean.TRUE.equals(equipmentTraining)) {
                warnings.add("Equipment training must be completed within first week");
                enrichedData.put("pendingTraining", getRequiredEquipmentTraining(request.department()));
            }
        }

        // Rule 3: Union membership status
        Object unionStatus = enrichedData.get("unionMembershipStatus");
        if (unionStatus == null) {
            warnings.add("Union membership status should be recorded");
            enrichedData.put("unionMembershipStatus", "PENDING");
        }

        // Rule 4: Emergency contact required (safety)
        Object emergencyContact = enrichedData.get("emergencyContact");
        if (emergencyContact == null) {
            errors.add("Emergency contact is required for safety compliance");
        }

        // Rule 5: Steel-toe boots acknowledgment for floor workers
        if (isFloorWorker) {
            Object bootsAck = enrichedData.get("steelToeBootsAcknowledged");
            if (bootsAck == null || !Boolean.TRUE.equals(bootsAck)) {
                warnings.add("Steel-toe boots acknowledgment required before floor access");
            }
        }

        // Enrich with ManufacturingCo-specific data
        enrichedData.put("floorWorker", isFloorWorker);
        enrichedData.put("safetyBriefingRequired", true);
        if (isFloorWorker) {
            enrichedData.put("lockerAssignment", "PENDING");
            enrichedData.put("badgeType", "FLOOR_ACCESS");
        } else {
            enrichedData.put("badgeType", "OFFICE_ONLY");
        }

        return new ValidationResult(errors.isEmpty(), errors, warnings, enrichedData);
    }

    // ========== DEFAULT VALIDATION ==========
    private ValidationResult validateDefaultEmployee(CreateEmployeeRequest request) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // Basic validation
        if (request.fullName() == null || request.fullName().trim().isEmpty()) {
            errors.add("Full name is required");
        }

        if (request.email() == null || !request.email().contains("@")) {
            errors.add("Valid email is required");
        }

        if (request.department() == null || request.department().trim().isEmpty()) {
            errors.add("Department is required");
        }

        // Check for duplicate email
        if (employeeRepository.existsByEmail(request.email())) {
            errors.add("Email already exists");
        }

        return new ValidationResult(errors.isEmpty(), errors, warnings, request.metadata());
    }

    // Helper methods
    private boolean checkTechCorpEmployeeDirectory(String name) {
        // Simulated directory check
        return false;
    }

    private String generateSlackHandle(String fullName) {
        return fullName.toLowerCase().replace(" ", ".").replaceAll("[^a-z.]", "");
    }

    private LicenseVerificationResult verifyMedicalLicense(String licenseNumber) {
        // Simulated license verification
        return new LicenseVerificationResult(true, null, LocalDate.now().plusYears(2), 730);
    }

    private List<String> getRequiredEquipmentTraining(String department) {
        return switch (department) {
            case "Assembly" -> List.of("Conveyor Safety", "Hand Tool Operation", "Lifting Techniques");
            case "Welding" -> List.of("Welding Safety", "Gas Handling", "Fire Prevention");
            case "QC" -> List.of("Measurement Tools", "Quality Standards", "Defect Identification");
            case "Maintenance" -> List.of("Electrical Safety", "Lockout/Tagout", "Machine Maintenance");
            default -> List.of("General Safety Orientation");
        };
    }
}

record LicenseVerificationResult(boolean valid, String reason, LocalDate expiryDate, int expiryDays) {}
```

### 6.2 Employee Service - onboardEmployee()

```java
public OnboardingResult onboardEmployee(Employee employee) {
    String tenantId = TenantContext.getTenantId();

    // First, execute default onboarding
    OnboardingResult defaultResult = executeDefaultOnboarding(employee);

    // Then, execute tenant-specific enhancements
    if (TenantConstants.TECHCORP.equals(tenantId)) {
        return enhanceWithTechCorpOnboarding(employee, defaultResult);
    } else if (TenantConstants.HEALTHCARE.equals(tenantId)) {
        return enhanceWithHealthCareOnboarding(employee, defaultResult);
    } else if (TenantConstants.MANUFACTURING.equals(tenantId)) {
        return enhanceWithManufacturingOnboarding(employee, defaultResult);
    }

    return defaultResult;
}

private OnboardingResult executeDefaultOnboarding(Employee employee) {
    List<OnboardingAction> actions = new ArrayList<>();
    Map<String, Object> metadata = new HashMap<>();

    // Calculate probation end date (90 days)
    LocalDate probationEnd = employee.getHireDate().plusDays(90);
    actions.add(new OnboardingAction("PROBATION_SET", "Probation period ends " + probationEnd, "COMPLETED",
        Map.of("probationEndDate", probationEnd)));

    // Generate employee code
    String employeeCode = "EMP-" + employee.getId().toString().substring(0, 8).toUpperCase();
    actions.add(new OnboardingAction("CODE_GENERATED", "Employee code: " + employeeCode, "COMPLETED",
        Map.of("employeeCode", employeeCode)));

    metadata.put("probationEndDate", probationEnd);
    metadata.put("employeeCode", employeeCode);
    metadata.put("onboardingCompletedAt", LocalDateTime.now());

    return new OnboardingResult(employee.getId(), actions, metadata);
}

// ========== TECHCORP ONBOARDING ==========
private OnboardingResult enhanceWithTechCorpOnboarding(Employee employee, OnboardingResult defaultResult) {
    List<OnboardingAction> actions = new ArrayList<>(defaultResult.actions());
    Map<String, Object> metadata = new HashMap<>(defaultResult.metadata());
    Map<String, Object> empMetadata = employee.getMetadata() != null ? employee.getMetadata() : Map.of();

    String department = employee.getDepartment();
    String githubUsername = empMetadata.get("githubUsername") != null ? empMetadata.get("githubUsername").toString() : "";

    // 1. GitHub organization account
    String githubTeam = department.toLowerCase().replace(" ", "-");
    actions.add(new OnboardingAction("GITHUB_ACCOUNT",
        "Created GitHub org account with team: " + githubTeam, "COMPLETED",
        Map.of("githubUsername", githubUsername, "team", githubTeam, "org", "techcorp")));

    // 2. Slack account
    String slackHandle = generateSlackHandle(employee.getFullName());
    String slackChannel = "#" + department.toLowerCase().replace(" ", "-");
    actions.add(new OnboardingAction("SLACK_ACCOUNT",
        "Created Slack account @" + slackHandle + " in " + slackChannel, "COMPLETED",
        Map.of("slackHandle", slackHandle, "channel", slackChannel)));

    // 3. JIRA account
    String jiraProject = department.equals("Engineering") ? "ENG" : department.substring(0, 3).toUpperCase();
    actions.add(new OnboardingAction("JIRA_ACCOUNT",
        "Created JIRA account with project access: " + jiraProject, "COMPLETED",
        Map.of("jiraProject", jiraProject)));

    // 4. Welcome email
    actions.add(new OnboardingAction("WELCOME_EMAIL",
        "Welcome email sent via SendGrid", "COMPLETED",
        Map.of("emailTemplate", "techcorp-welcome-v2", "sentTo", employee.getEmail())));

    // 5. Tech orientation scheduling
    LocalDate nextWeekday = getNextWeekday(LocalDate.now());
    LocalTime orientationTime = LocalTime.of(10, 0);
    actions.add(new OnboardingAction("ORIENTATION_SCHEDULED",
        "Tech orientation scheduled for " + nextWeekday + " at " + orientationTime, "COMPLETED",
        Map.of("date", nextWeekday, "time", orientationTime, "platform", "Google Meet")));

    // 6. Mentor assignment for Engineering
    if ("Engineering".equals(department)) {
        String mentor = assignMentor(department);
        actions.add(new OnboardingAction("MENTOR_ASSIGNED",
            "Mentor assigned: " + mentor, "COMPLETED",
            Map.of("mentorName", mentor, "mentorshipDuration", "90 days")));
        metadata.put("assignedMentor", mentor);
    }

    // 7. Equipment provisioning
    actions.add(new OnboardingAction("EQUIPMENT_REQUEST",
        "MacBook Pro M3 provisioning requested from IT", "PENDING",
        Map.of("equipmentType", "MacBook Pro M3", "estimatedDelivery", "3-5 business days")));

    metadata.put("techCorpOnboardingComplete", true);
    metadata.put("toolsProvisioned", List.of("GitHub", "Slack", "JIRA"));

    return new OnboardingResult(employee.getId(), actions, metadata);
}

// ========== HEALTHCARE ONBOARDING ==========
private OnboardingResult enhanceWithHealthCareOnboarding(Employee employee, OnboardingResult defaultResult) {
    List<OnboardingAction> actions = new ArrayList<>(defaultResult.actions());
    Map<String, Object> metadata = new HashMap<>(defaultResult.metadata());
    Map<String, Object> empMetadata = employee.getMetadata() != null ? employee.getMetadata() : Map.of();

    boolean isClinical = TenantConstants.HEALTHCARE_CLINICAL_DEPARTMENTS.contains(employee.getDepartment());

    // 1. HIPAA verification
    actions.add(new OnboardingAction("HIPAA_VERIFICATION",
        "HIPAA training completion verified", "COMPLETED",
        Map.of("trainingDate", empMetadata.getOrDefault("hipaaTrainingDate", "pending"))));

    // 2. Credential verification for clinical
    if (isClinical) {
        actions.add(new OnboardingAction("CREDENTIAL_VERIFICATION",
            "Medical credential verification scheduled", "PENDING",
            Map.of("licenseNumber", empMetadata.getOrDefault("medicalLicenseNumber", "N/A"),
                   "verificationDeadline", LocalDate.now().plusDays(30))));
    }

    // 3. Hospital badge
    actions.add(new OnboardingAction("BADGE_REQUEST",
        "Hospital badge request submitted (photo required)", "PENDING",
        Map.of("badgeType", isClinical ? "CLINICAL_ACCESS" : "ADMIN_ACCESS",
               "photoRequired", true)));

    // 4. Orientation scheduling
    String orientationType = isClinical ? "IN_PERSON" : "VIRTUAL";
    actions.add(new OnboardingAction("ORIENTATION_SCHEDULED",
        orientationType + " orientation scheduled", "PENDING",
        Map.of("type", orientationType,
               "duration", isClinical ? "8 hours" : "4 hours",
               "location", isClinical ? "Main Hospital Campus" : "Online")));

    // 5. Department supervisor assignment
    String supervisor = assignDepartmentSupervisor(employee.getDepartment());
    actions.add(new OnboardingAction("SUPERVISOR_ASSIGNED",
        "Department supervisor: " + supervisor, "COMPLETED",
        Map.of("supervisorName", supervisor)));

    // 6. EHR system access
    String ehrRole = isClinical ? "CLINICAL_USER" : "VIEW_ONLY";
    actions.add(new OnboardingAction("EHR_ACCESS",
        "EHR system access created with role: " + ehrRole, "COMPLETED",
        Map.of("ehrRole", ehrRole, "system", "Epic")));

    // 7. Certification reminders for clinical
    if (isClinical) {
        Object licenseExpiry = empMetadata.get("licenseExpiryDate");
        if (licenseExpiry != null) {
            actions.add(new OnboardingAction("RENEWAL_REMINDER",
                "License renewal reminder set", "COMPLETED",
                Map.of("expiryDate", licenseExpiry, "reminderDays", 90)));
        }
    }

    metadata.put("healthCareOnboardingComplete", true);
    metadata.put("clinicalStaff", isClinical);

    return new OnboardingResult(employee.getId(), actions, metadata);
}

// ========== MANUFACTURING ONBOARDING ==========
private OnboardingResult enhanceWithManufacturingOnboarding(Employee employee, OnboardingResult defaultResult) {
    List<OnboardingAction> actions = new ArrayList<>(defaultResult.actions());
    Map<String, Object> metadata = new HashMap<>(defaultResult.metadata());
    Map<String, Object> empMetadata = employee.getMetadata() != null ? employee.getMetadata() : Map.of();

    boolean isFloorWorker = TenantConstants.MANUFACTURING_FLOOR_DEPARTMENTS.contains(employee.getDepartment());

    // 1. Safety equipment for floor workers
    if (isFloorWorker) {
        actions.add(new OnboardingAction("SAFETY_EQUIPMENT",
            "Safety equipment issued (hard hat, safety glasses, steel-toe boots)", "PENDING",
            Map.of("items", List.of("Hard Hat", "Safety Glasses", "Steel-Toe Boots"),
                   "pickupLocation", "Equipment Room A")));
    }

    // 2. Safety orientation
    String orientationType = isFloorWorker ? "IN_PERSON_MANDATORY" : "VIRTUAL";
    actions.add(new OnboardingAction("SAFETY_ORIENTATION",
        "Safety orientation (" + orientationType + ") scheduled", "PENDING",
        Map.of("type", orientationType,
               "duration", isFloorWorker ? "4 hours" : "1 hour",
               "location", isFloorWorker ? "Training Center" : "Online")));

    // 3. Union paperwork
    Object unionStatus = empMetadata.get("unionMembershipStatus");
    if ("UNION".equals(unionStatus)) {
        actions.add(new OnboardingAction("UNION_PAPERWORK",
            "Union membership paperwork submitted", "PENDING",
            Map.of("union", "United Manufacturing Workers Local 123")));
    }

    // 4. Time clock badge
    actions.add(new OnboardingAction("TIME_BADGE",
        "Time clock badge created", "COMPLETED",
        Map.of("badgeNumber", "TB-" + employee.getId().toString().substring(0, 6).toUpperCase())));

    // 5. Locker assignment for floor workers
    if (isFloorWorker) {
        String lockerNumber = assignLocker(employee.getDepartment());
        actions.add(new OnboardingAction("LOCKER_ASSIGNED",
            "Locker assigned: " + lockerNumber, "COMPLETED",
            Map.of("lockerNumber", lockerNumber, "location", "Floor " + getFloorForDepartment(employee.getDepartment()))));
        metadata.put("lockerNumber", lockerNumber);
    }

    // 6. Equipment training
    if (isFloorWorker) {
        List<String> requiredTraining = getRequiredEquipmentTraining(employee.getDepartment());
        actions.add(new OnboardingAction("EQUIPMENT_TRAINING",
            "Equipment training scheduled", "PENDING",
            Map.of("courses", requiredTraining, "deadline", LocalDate.now().plusDays(7))));
    }

    // 7. Management training for supervisors
    if (employee.getPosition() != null && employee.getPosition().toLowerCase().contains("supervisor")) {
        actions.add(new OnboardingAction("MANAGEMENT_TRAINING",
            "Management training enrollment", "PENDING",
            Map.of("course", "Frontline Leadership Program", "duration", "2 weeks")));
    }

    metadata.put("manufacturingOnboardingComplete", true);
    metadata.put("floorWorker", isFloorWorker);
    metadata.put("shiftAssignment", empMetadata.getOrDefault("shiftAssignment", "PENDING"));

    return new OnboardingResult(employee.getId(), actions, metadata);
}

// Helper methods
private LocalDate getNextWeekday(LocalDate date) {
    LocalDate next = date.plusDays(1);
    while (next.getDayOfWeek() == java.time.DayOfWeek.SATURDAY ||
           next.getDayOfWeek() == java.time.DayOfWeek.SUNDAY) {
        next = next.plusDays(1);
    }
    return next;
}

private String assignMentor(String department) {
    // Simulated mentor assignment
    return "Senior Engineer " + UUID.randomUUID().toString().substring(0, 4);
}

private String assignDepartmentSupervisor(String department) {
    // Simulated supervisor assignment
    return department + " Supervisor";
}

private String assignLocker(String department) {
    // Simulated locker assignment
    return "L-" + department.substring(0, 3).toUpperCase() + "-" + (int)(Math.random() * 100);
}

private int getFloorForDepartment(String department) {
    return switch (department) {
        case "Assembly", "Packaging" -> 1;
        case "Welding", "QC" -> 2;
        case "Maintenance", "Logistics" -> 3;
        default -> 1;
    };
}
```

### 6.3 Leave Service - calculateLeaveBalance()

```java
public LeaveBalanceDTO calculateLeaveBalance(UUID employeeId, LeaveType leaveType) {
    String tenantId = TenantContext.getTenantId();

    if (TenantConstants.TECHCORP.equals(tenantId)) {
        return calculateTechCorpBalance(employeeId, leaveType);
    } else if (TenantConstants.HEALTHCARE.equals(tenantId)) {
        return calculateHealthCareBalance(employeeId, leaveType);
    } else if (TenantConstants.MANUFACTURING.equals(tenantId)) {
        return calculateManufacturingBalance(employeeId, leaveType);
    }

    return calculateDefaultBalance(employeeId, leaveType);
}

// ========== TECHCORP - UNLIMITED PTO ==========
private LeaveBalanceDTO calculateTechCorpBalance(UUID employeeId, LeaveType leaveType) {
    Employee employee = getEmployeeById(employeeId);
    int year = LocalDate.now().getYear();

    // Get current usage
    int usedDays = getUsedDays(employeeId, leaveType, year);

    int entitledDays;
    Map<String, Object> metadata = new HashMap<>();

    if (leaveType == LeaveType.ANNUAL) {
        // Unlimited PTO
        entitledDays = 999;
        metadata.put("policy", "UNLIMITED_PTO");
        metadata.put("recommendedMinimum", 15);

        // Usage tracking
        if (usedDays < 5) {
            metadata.put("usageStatus", "LOW_USAGE");
            metadata.put("usageWarning", "You've only taken " + usedDays + " days. We recommend at least 15 days per year.");
        } else if (usedDays > 35) {
            metadata.put("usageStatus", "HIGH_USAGE");
            metadata.put("usageNote", "High PTO usage detected. Please ensure project commitments are covered.");
        } else {
            metadata.put("usageStatus", "HEALTHY");
        }
    } else {
        // Standard limits for other leave types
        entitledDays = switch (leaveType) {
            case SICK -> 15;
            case PERSONAL -> 5;
            case BEREAVEMENT -> 5;
            case MATERNITY -> 120;
            case PATERNITY -> 20;
            default -> 0;
        };
        metadata.put("policy", "STANDARD");
    }

    metadata.put("analyticsTracking", true);
    metadata.put("tenantPolicy", "TechCorp Unlimited PTO");

    int availableDays = entitledDays - usedDays;

    return new LeaveBalanceDTO(
        UUID.randomUUID(),
        employeeId,
        leaveType,
        year,
        entitledDays,
        usedDays,
        0, // No carryover for unlimited PTO
        0,
        availableDays,
        metadata
    );
}

// ========== HEALTHCARE - TENURE-BASED ==========
private LeaveBalanceDTO calculateHealthCareBalance(UUID employeeId, LeaveType leaveType) {
    Employee employee = getEmployeeById(employeeId);
    int year = LocalDate.now().getYear();

    // Calculate years of service
    long yearsOfService = ChronoUnit.YEARS.between(employee.getHireDate(), LocalDate.now());

    int usedDays = getUsedDays(employeeId, leaveType, year);
    int carriedOver = getCarriedOverDays(employeeId, leaveType, year);

    int entitledDays;
    Map<String, Object> metadata = new HashMap<>();

    if (leaveType == LeaveType.ANNUAL) {
        // Tenure-based calculation
        if (yearsOfService < 2) {
            entitledDays = 15;
            metadata.put("tier", "TIER_1");
            metadata.put("nextTier", "TIER_2");
            metadata.put("daysUntilNextTier", ChronoUnit.DAYS.between(LocalDate.now(), employee.getHireDate().plusYears(2)));
        } else if (yearsOfService < 5) {
            entitledDays = 20;
            metadata.put("tier", "TIER_2");
            metadata.put("nextTier", "TIER_3");
            metadata.put("daysUntilNextTier", ChronoUnit.DAYS.between(LocalDate.now(), employee.getHireDate().plusYears(5)));
        } else if (yearsOfService < 10) {
            entitledDays = 25;
            metadata.put("tier", "TIER_3");
            metadata.put("nextTier", "TIER_4");
            metadata.put("daysUntilNextTier", ChronoUnit.DAYS.between(LocalDate.now(), employee.getHireDate().plusYears(10)));
        } else {
            entitledDays = 30;
            metadata.put("tier", "TIER_4_MAX");
            metadata.put("nextTier", null);
        }

        // Cap carryover at 10 days
        carriedOver = Math.min(carriedOver, 10);
        metadata.put("maxCarryover", 10);

    } else {
        entitledDays = switch (leaveType) {
            case SICK -> 12;
            case MENTAL_HEALTH -> 5;
            case BEREAVEMENT -> 5;
            case MATERNITY -> 120;
            case PATERNITY -> 20;
            default -> 0;
        };
    }

    // Sabbatical eligibility
    if (yearsOfService >= 7) {
        metadata.put("sabbaticalEligible", true);
        metadata.put("sabbaticalDuration", "4 weeks");
    }

    metadata.put("yearsOfService", yearsOfService);
    metadata.put("policy", "TENURE_BASED_ACCRUAL");
    metadata.put("tenantPolicy", "HealthCare Inc Tenure-Based Leave");

    int availableDays = entitledDays + carriedOver - usedDays;

    return new LeaveBalanceDTO(
        UUID.randomUUID(),
        employeeId,
        leaveType,
        year,
        entitledDays,
        usedDays,
        carriedOver,
        0,
        availableDays,
        metadata
    );
}

// ========== MANUFACTURING - SHIFT-BASED ==========
private LeaveBalanceDTO calculateManufacturingBalance(UUID employeeId, LeaveType leaveType) {
    Employee employee = getEmployeeById(employeeId);
    int year = LocalDate.now().getYear();

    Map<String, Object> empMetadata = employee.getMetadata() != null ? employee.getMetadata() : Map.of();
    String shift = empMetadata.getOrDefault("shiftAssignment", "DAY").toString();
    boolean isUnion = "UNION".equals(empMetadata.get("unionMembershipStatus"));

    int usedDays = getUsedDays(employeeId, leaveType, year);

    int entitledDays;
    Map<String, Object> metadata = new HashMap<>();

    if (leaveType == LeaveType.ANNUAL) {
        // Shift-based calculation
        entitledDays = switch (shift) {
            case "DAY" -> 18;
            case "SWING" -> 20;
            case "NIGHT" -> 22;
            case "ROTATING" -> 20;
            default -> 18;
        };

        // Union bonus
        if (isUnion) {
            entitledDays += 2;
            metadata.put("unionBonus", 2);
        }

        metadata.put("shiftType", shift);
        metadata.put("shiftDifferential", !shift.equals("DAY"));

    } else {
        entitledDays = switch (leaveType) {
            case SICK -> 10;
            case PERSONAL -> 3;
            case BEREAVEMENT -> 5;
            case MATERNITY -> 90;
            case PATERNITY -> 15;
            default -> 0;
        };
    }

    // Overtime conversion info
    Double overtimeHours = (Double) empMetadata.get("accumulatedOvertimeHours");
    if (overtimeHours != null && overtimeHours > 0) {
        int convertiblePTO = (int) (overtimeHours / 8 * 1.5); // 1.5:1 ratio
        metadata.put("overtimeHours", overtimeHours);
        metadata.put("convertibleToPTO", convertiblePTO);
        metadata.put("conversionNote", "You can convert " + overtimeHours + " OT hours to " + convertiblePTO + " PTO days");
    }

    metadata.put("unionMember", isUnion);
    metadata.put("policy", "SHIFT_BASED");
    metadata.put("tenantPolicy", "ManufacturingCo Shift-Based Leave");

    int availableDays = entitledDays - usedDays;

    return new LeaveBalanceDTO(
        UUID.randomUUID(),
        employeeId,
        leaveType,
        year,
        entitledDays,
        usedDays,
        0,
        0,
        availableDays,
        metadata
    );
}

// ========== DEFAULT BALANCE ==========
private LeaveBalanceDTO calculateDefaultBalance(UUID employeeId, LeaveType leaveType) {
    int year = LocalDate.now().getYear();
    int usedDays = getUsedDays(employeeId, leaveType, year);

    int entitledDays = switch (leaveType) {
        case ANNUAL -> 20;
        case SICK -> 10;
        case PERSONAL -> 3;
        case BEREAVEMENT -> 5;
        case MATERNITY -> 90;
        case PATERNITY -> 15;
        default -> 0;
    };

    return new LeaveBalanceDTO(
        UUID.randomUUID(),
        employeeId,
        leaveType,
        year,
        entitledDays,
        usedDays,
        0,
        0,
        entitledDays - usedDays,
        Map.of("policy", "DEFAULT")
    );
}

// Helper methods
private int getUsedDays(UUID employeeId, LeaveType leaveType, int year) {
    return leaveRepository.sumUsedDaysByEmployeeAndTypeAndYear(employeeId, leaveType, year);
}

private int getCarriedOverDays(UUID employeeId, LeaveType leaveType, int year) {
    return leaveBalanceRepository.findCarriedOverDays(employeeId, leaveType, year).orElse(0);
}

private Employee getEmployeeById(UUID employeeId) {
    // Would call employee service
    return employeeRepository.findById(employeeId).orElseThrow();
}
```

### 6.4 Leave Service - checkEligibility()

```java
public LeaveEligibilityResponse checkEligibility(UUID employeeId, CreateLeaveRequest request) {
    String tenantId = TenantContext.getTenantId();

    // Get default eligibility first
    LeaveEligibilityResponse defaultCheck = checkDefaultEligibility(employeeId, request);

    // Apply tenant-specific rules
    if (TenantConstants.TECHCORP.equals(tenantId)) {
        return checkTechCorpEligibility(employeeId, request, defaultCheck);
    } else if (TenantConstants.HEALTHCARE.equals(tenantId)) {
        return checkHealthCareEligibility(employeeId, request, defaultCheck);
    } else if (TenantConstants.MANUFACTURING.equals(tenantId)) {
        return checkManufacturingEligibility(employeeId, request, defaultCheck);
    }

    return defaultCheck;
}

private LeaveEligibilityResponse checkDefaultEligibility(UUID employeeId, CreateLeaveRequest request) {
    List<String> reasons = new ArrayList<>();
    List<String> warnings = new ArrayList<>();

    // Check balance
    LeaveBalanceDTO balance = calculateLeaveBalance(employeeId, request.leaveType());
    long requestedDays = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;

    if (balance.availableDays() < requestedDays) {
        reasons.add("Insufficient leave balance. Available: " + balance.availableDays() + ", Requested: " + requestedDays);
    }

    // Check for overlapping leaves
    if (hasOverlappingLeave(employeeId, request.startDate(), request.endDate())) {
        reasons.add("Overlapping leave request exists");
    }

    // Check minimum notice (3 days for planned leave)
    if (request.leaveType() == LeaveType.ANNUAL &&
        ChronoUnit.DAYS.between(LocalDate.now(), request.startDate()) < 3) {
        warnings.add("Less than 3 days notice for planned leave");
    }

    return new LeaveEligibilityResponse(
        reasons.isEmpty(),
        reasons,
        warnings,
        Map.of("balanceChecked", true, "requestedDays", requestedDays)
    );
}

// ========== TECHCORP ELIGIBILITY ==========
private LeaveEligibilityResponse checkTechCorpEligibility(UUID employeeId, CreateLeaveRequest request, LeaveEligibilityResponse defaultCheck) {
    List<String> reasons = new ArrayList<>(defaultCheck.reasons());
    List<String> warnings = new ArrayList<>(defaultCheck.warnings());
    Map<String, Object> metadata = new HashMap<>(defaultCheck.metadata());

    long requestedDays = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;

    // Check for project deadline conflicts (simulated)
    List<String> conflictingProjects = checkProjectConflicts(employeeId, request.startDate(), request.endDate());
    if (!conflictingProjects.isEmpty()) {
        warnings.add("Potential project deadline conflicts: " + String.join(", ", conflictingProjects));
        metadata.put("projectConflicts", conflictingProjects);
    }

    // Check backup coverage for > 3 days
    if (requestedDays > 3) {
        boolean hasBackup = checkBackupCoverage(employeeId, request.startDate(), request.endDate());
        if (!hasBackup) {
            warnings.add("No backup coverage assigned. Please arrange backup before approval.");
            metadata.put("backupRequired", true);
        }
    }

    // Unlimited PTO doesn't check balance for annual leave
    if (request.leaveType() == LeaveType.ANNUAL) {
        reasons.removeIf(r -> r.contains("Insufficient leave balance"));
        metadata.put("unlimitedPTO", true);
    }

    metadata.put("tenantPolicy", "TechCorp");

    return new LeaveEligibilityResponse(reasons.isEmpty(), reasons, warnings, metadata);
}

// ========== HEALTHCARE ELIGIBILITY ==========
private LeaveEligibilityResponse checkHealthCareEligibility(UUID employeeId, CreateLeaveRequest request, LeaveEligibilityResponse defaultCheck) {
    List<String> reasons = new ArrayList<>(defaultCheck.reasons());
    List<String> warnings = new ArrayList<>(defaultCheck.warnings());
    Map<String, Object> metadata = new HashMap<>(defaultCheck.metadata());

    Employee employee = getEmployeeById(employeeId);
    boolean isClinical = TenantConstants.HEALTHCARE_CLINICAL_DEPARTMENTS.contains(employee.getDepartment());
    long requestedDays = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;

    // Check staffing coverage
    if (isClinical) {
        boolean hasMinimumStaff = checkMinimumStaffing(employee.getDepartment(), request.startDate(), request.endDate());
        if (!hasMinimumStaff) {
            reasons.add("Department does not meet minimum staffing requirements for requested dates");
            metadata.put("staffingIssue", true);
        }
    }

    // Advance notice requirement for > 3 days
    if (requestedDays > 3) {
        long noticeDays = ChronoUnit.DAYS.between(LocalDate.now(), request.startDate());
        if (noticeDays < 28) {
            warnings.add("Less than 4 weeks notice for extended leave. May require additional approval.");
            metadata.put("shortNotice", true);
        }
    }

    // Committee approval info
    if (requestedDays > 5) {
        warnings.add("HR committee approval required for leaves > 5 days");
        metadata.put("committeeApprovalRequired", true);
    }

    if (isClinical && requestedDays >= 3) {
        warnings.add("Medical director approval required for clinical staff leaves >= 3 days");
        metadata.put("medicalDirectorApprovalRequired", true);
    }

    metadata.put("clinicalStaff", isClinical);
    metadata.put("tenantPolicy", "HealthCare Inc");

    return new LeaveEligibilityResponse(reasons.isEmpty(), reasons, warnings, metadata);
}

// ========== MANUFACTURING ELIGIBILITY ==========
private LeaveEligibilityResponse checkManufacturingEligibility(UUID employeeId, CreateLeaveRequest request, LeaveEligibilityResponse defaultCheck) {
    List<String> reasons = new ArrayList<>(defaultCheck.reasons());
    List<String> warnings = new ArrayList<>(defaultCheck.warnings());
    Map<String, Object> metadata = new HashMap<>(defaultCheck.metadata());

    Employee employee = getEmployeeById(employeeId);
    Map<String, Object> empMetadata = employee.getMetadata() != null ? employee.getMetadata() : Map.of();
    boolean isFloorWorker = TenantConstants.MANUFACTURING_FLOOR_DEPARTMENTS.contains(employee.getDepartment());
    String shift = empMetadata.getOrDefault("shiftAssignment", "DAY").toString();
    boolean isUnion = "UNION".equals(empMetadata.get("unionMembershipStatus"));

    long requestedDays = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;

    // Check production schedule blackout
    List<LocalDate> blackoutDates = getProductionBlackoutDates(request.startDate(), request.endDate());
    if (!blackoutDates.isEmpty()) {
        reasons.add("Requested dates conflict with production blackout period");
        metadata.put("blackoutDates", blackoutDates);
    }

    // Check shift coverage
    if (isFloorWorker) {
        boolean hasShiftCoverage = checkShiftCoverage(shift, employee.getDepartment(), request.startDate(), request.endDate());
        if (!hasShiftCoverage) {
            reasons.add("Insufficient shift coverage for " + shift + " shift");
            metadata.put("shiftCoverageIssue", true);
        }

        // Check critical skills coverage
        List<String> criticalSkills = getCriticalSkills(employeeId);
        if (!criticalSkills.isEmpty()) {
            boolean skillsCovered = checkSkillsCoverage(criticalSkills, request.startDate(), request.endDate());
            if (!skillsCovered) {
                warnings.add("Critical skills may not be covered: " + String.join(", ", criticalSkills));
                metadata.put("criticalSkillsAtRisk", criticalSkills);
            }
        }
    }

    // Union contract provisions
    if (isUnion) {
        // Union members have guaranteed leave approval for certain periods
        if (isUnionGuaranteedPeriod(request.startDate(), request.endDate())) {
            metadata.put("unionGuaranteed", true);
            warnings.clear();
            reasons.clear();
        }
    }

    // Holiday week seniority check
    if (isHolidayWeek(request.startDate())) {
        LocalDate hireDate = employee.getHireDate();
        int seniorityRank = calculateSeniorityRank(employeeId, shift);
        metadata.put("seniorityRank", seniorityRank);
        warnings.add("Holiday week leave granted by seniority. Your rank: " + seniorityRank);
    }

    // Production peak notice requirement
    if (isProductionPeakPeriod(request.startDate()) &&
        ChronoUnit.DAYS.between(LocalDate.now(), request.startDate()) < 14) {
        warnings.add("Production peak period requires 2-week advance notice");
        metadata.put("peakPeriodNotice", true);
    }

    metadata.put("floorWorker", isFloorWorker);
    metadata.put("shift", shift);
    metadata.put("unionMember", isUnion);
    metadata.put("tenantPolicy", "ManufacturingCo");

    return new LeaveEligibilityResponse(reasons.isEmpty(), reasons, warnings, metadata);
}

// Helper methods (simulated)
private boolean hasOverlappingLeave(UUID employeeId, LocalDate start, LocalDate end) {
    return leaveRepository.existsOverlapping(employeeId, start, end);
}

private List<String> checkProjectConflicts(UUID employeeId, LocalDate start, LocalDate end) {
    // Simulated - would integrate with project management system
    return List.of();
}

private boolean checkBackupCoverage(UUID employeeId, LocalDate start, LocalDate end) {
    // Simulated
    return true;
}

private boolean checkMinimumStaffing(String department, LocalDate start, LocalDate end) {
    // Simulated
    return true;
}

private List<LocalDate> getProductionBlackoutDates(LocalDate start, LocalDate end) {
    // Simulated - would check production calendar
    return List.of();
}

private boolean checkShiftCoverage(String shift, String department, LocalDate start, LocalDate end) {
    // Simulated
    return true;
}

private List<String> getCriticalSkills(UUID employeeId) {
    // Simulated
    return List.of();
}

private boolean checkSkillsCoverage(List<String> skills, LocalDate start, LocalDate end) {
    // Simulated
    return true;
}

private boolean isUnionGuaranteedPeriod(LocalDate start, LocalDate end) {
    // Simulated - union contract guaranteed periods
    return false;
}

private boolean isHolidayWeek(LocalDate date) {
    // Simulated - check if date falls in holiday week
    return false;
}

private int calculateSeniorityRank(UUID employeeId, String shift) {
    // Simulated
    return 1;
}

private boolean isProductionPeakPeriod(LocalDate date) {
    // Simulated - Q4 is typically peak for manufacturing
    return date.getMonthValue() >= 10 && date.getMonthValue() <= 12;
}
```

### 6.5 Leave Service - processApproval()

```java
public LeaveApprovalResponse processApproval(LeaveApprovalRequest request) {
    String tenantId = TenantContext.getTenantId();

    if (TenantConstants.TECHCORP.equals(tenantId)) {
        return processTechCorpApproval(request);
    } else if (TenantConstants.HEALTHCARE.equals(tenantId)) {
        return processHealthCareApproval(request);
    } else if (TenantConstants.MANUFACTURING.equals(tenantId)) {
        return processManufacturingApproval(request);
    }

    return processDefaultApproval(request);
}

// Implement tenant-specific approval workflows following the same pattern...
// Each tenant has different approval chains, notification rules, etc.
```

---

## 7. DATABASE SCHEMA

### Per-Tenant Schema (tenant_001, tenant_002, tenant_003)

Each tenant schema contains identical table structures:

```sql
-- Create tenant schema
CREATE SCHEMA IF NOT EXISTS tenant_001;
CREATE SCHEMA IF NOT EXISTS tenant_002;
CREATE SCHEMA IF NOT EXISTS tenant_003;

-- employees table (per tenant schema)
CREATE TABLE employees (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    department VARCHAR(100),
    position VARCHAR(100),
    hire_date DATE,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- leaves table (per tenant schema)
CREATE TABLE leaves (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID NOT NULL REFERENCES employees(id),
    leave_type VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason TEXT,
    status VARCHAR(20) DEFAULT 'PENDING',
    approved_by UUID,
    approved_at TIMESTAMP,
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- leave_balance table (per tenant schema)
CREATE TABLE leave_balance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID NOT NULL REFERENCES employees(id),
    leave_type VARCHAR(50) NOT NULL,
    year INTEGER NOT NULL,
    entitled_days INTEGER DEFAULT 0,
    used_days INTEGER DEFAULT 0,
    carried_over_days INTEGER DEFAULT 0,
    pending_days INTEGER DEFAULT 0,
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(employee_id, leave_type, year)
);

-- attendance table (per tenant schema)
CREATE TABLE attendance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID NOT NULL REFERENCES employees(id),
    date DATE NOT NULL,
    check_in_time TIME,
    check_out_time TIME,
    status VARCHAR(20) DEFAULT 'PRESENT',
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(employee_id, date)
);

-- payroll table (per tenant schema)
CREATE TABLE payroll (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID NOT NULL REFERENCES employees(id),
    pay_period_start DATE NOT NULL,
    pay_period_end DATE NOT NULL,
    base_salary DECIMAL(12, 2) NOT NULL,
    deductions DECIMAL(12, 2) DEFAULT 0,
    bonuses DECIMAL(12, 2) DEFAULT 0,
    net_pay DECIMAL(12, 2),
    status VARCHAR(20) DEFAULT 'PENDING',
    paid_at TIMESTAMP,
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes
CREATE INDEX idx_employees_email ON employees(email);
CREATE INDEX idx_employees_department ON employees(department);
CREATE INDEX idx_leaves_employee_id ON leaves(employee_id);
CREATE INDEX idx_leaves_status ON leaves(status);
CREATE INDEX idx_leave_balance_employee ON leave_balance(employee_id);
CREATE INDEX idx_attendance_employee_date ON attendance(employee_id, date);
CREATE INDEX idx_payroll_employee ON payroll(employee_id);
```

### Sample Data for Testing

```sql
-- TechCorp (tenant_001) sample employee
SET search_path TO tenant_001;

INSERT INTO employees (id, full_name, email, department, position, hire_date, status, metadata)
VALUES (
    'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
    'John Developer',
    'john.developer@techcorp.com',
    'Engineering',
    'Senior Software Engineer',
    '2023-01-15',
    'ACTIVE',
    '{
        "githubUsername": "johndeveloper",
        "slackHandle": "john.developer",
        "techStack": ["Java", "Python", "React"],
        "teamLead": false
    }'::jsonb
);

-- HealthCare (tenant_002) sample employee
SET search_path TO tenant_002;

INSERT INTO employees (id, full_name, email, department, position, hire_date, status, metadata)
VALUES (
    'b2c3d4e5-f6a7-8901-bcde-f23456789012',
    'Dr. Sarah Nurse',
    'sarah.nurse@healthcare-inc.com',
    'Nursing',
    'Registered Nurse',
    '2020-06-01',
    'ACTIVE',
    '{
        "hipaaTrainingCompleted": true,
        "hipaaTrainingDate": "2024-01-15",
        "medicalLicenseNumber": "RN-123456",
        "licenseExpiryDate": "2026-06-01",
        "backgroundCheckStatus": "CLEARED",
        "emergencyContact": {"name": "John Nurse", "phone": "555-1234"}
    }'::jsonb
);

-- ManufacturingCo (tenant_003) sample employee
SET search_path TO tenant_003;

INSERT INTO employees (id, full_name, email, department, position, hire_date, status, metadata)
VALUES (
    'c3d4e5f6-a7b8-9012-cdef-345678901234',
    'Mike Worker',
    'mike.worker@manufacturing-co.com',
    'Assembly',
    'Assembly Line Worker',
    '2022-03-10',
    'ACTIVE',
    '{
        "shiftAssignment": "DAY",
        "safetyCertification": true,
        "equipmentTrainingCompleted": true,
        "unionMembershipStatus": "UNION",
        "emergencyContact": {"name": "Jane Worker", "phone": "555-5678"},
        "lockerNumber": "L-ASM-42",
        "accumulatedOvertimeHours": 24.5
    }'::jsonb
);
```

---

## 8. API SPECIFICATIONS

### Common Headers

All requests must include:
- `X-Tenant-ID` (required): Tenant identifier (tenant_001, tenant_002, or tenant_003)
- `X-User-ID` (optional): Current user ID
- `X-Request-ID` (optional): Request correlation ID (auto-generated if not provided)

### Employee Service Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/employees` | Create employee (validates per tenant rules) |
| GET | `/api/employees` | List all employees |
| GET | `/api/employees/{id}` | Get employee by ID |
| PUT | `/api/employees/{id}` | Update employee |
| DELETE | `/api/employees/{id}` | Delete employee |

### Leave Service Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/leaves` | Create leave request |
| GET | `/api/leaves` | List all leave requests |
| GET | `/api/leaves/{id}` | Get leave request by ID |
| PUT | `/api/leaves/{id}` | Update leave request |
| DELETE | `/api/leaves/{id}` | Delete leave request |
| GET | `/api/leaves/employee/{employeeId}` | Get leaves by employee |
| GET | `/api/leaves/balance/{employeeId}` | Get leave balances (calculated per tenant policy) |
| GET | `/api/leaves/balance/{employeeId}/{leaveType}` | Get specific leave type balance |
| POST | `/api/leaves/check-eligibility` | Check leave eligibility |
| POST | `/api/leaves/approve` | Process leave approval |

### Attendance Service Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/attendance` | Record attendance |
| GET | `/api/attendance` | List all attendance records |
| GET | `/api/attendance/{id}` | Get attendance by ID |
| PUT | `/api/attendance/{id}` | Update attendance |
| DELETE | `/api/attendance/{id}` | Delete attendance |
| GET | `/api/attendance/employee/{employeeId}` | Get attendance by employee |
| POST | `/api/attendance/check-in/{employeeId}` | Check in |
| POST | `/api/attendance/check-out/{employeeId}` | Check out |

### Payroll Service Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/payroll` | Create payroll record |
| GET | `/api/payroll` | List all payroll records |
| GET | `/api/payroll/{id}` | Get payroll by ID |
| PUT | `/api/payroll/{id}` | Update payroll |
| DELETE | `/api/payroll/{id}` | Delete payroll |
| GET | `/api/payroll/employee/{employeeId}` | Get payroll by employee |
| POST | `/api/payroll/{id}/process` | Process payroll |
| POST | `/api/payroll/{id}/mark-paid` | Mark as paid |

---

## 9. TECHNOLOGY STACK

### Required Technologies

- **Java:** 17+ (recommend 21 for latest features)
- **Spring Boot:** 3.2+
- **Spring Data JPA:** With Hibernate
- **PostgreSQL:** 15+ (for JSONB support)
- **Maven:** 3.8+ (build tool)
- **Lombok:** 1.18+ (reduce boilerplate)
- **Jackson:** JSON processing
- **SpringDoc OpenAPI:** API documentation

### Dependencies (pom.xml)

```xml
<dependencies>
    <!-- Spring Boot Starters -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>

    <!-- Database -->
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>org.flywaydb</groupId>
        <artifactId>flyway-core</artifactId>
    </dependency>

    <!-- Utilities -->
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <optional>true</optional>
    </dependency>

    <!-- API Documentation -->
    <dependency>
        <groupId>org.springdoc</groupId>
        <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
        <version>2.3.0</version>
    </dependency>

    <!-- Testing -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

### Application Configuration (application.yml)

```yaml
spring:
  application:
    name: hr-payroll-before-system

  datasource:
    url: jdbc:postgresql://localhost:5432/hr_payroll_before
    username: postgres
    password: postgres
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5

  jpa:
    hibernate:
      ddl-auto: none
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
        format_sql: true
        multiTenancy: SCHEMA
        tenant_identifier_resolver: com.hrpayroll.multitenancy.TenantIdentifierResolver
        multi_tenant_connection_provider: com.hrpayroll.multitenancy.TenantConnectionProvider

  flyway:
    enabled: true
    baseline-on-migrate: true
    locations: classpath:db/migration

server:
  port: 8080

logging:
  level:
    com.hrpayroll: DEBUG
    org.hibernate.SQL: DEBUG
```

---

## 10. PROJECT STRUCTURE

```
hr-payroll-before-system/
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/
│   │   │       └── hrpayroll/
│   │   │           ├── HrPayrollApplication.java
│   │   │           │
│   │   │           ├── config/
│   │   │           │   ├── WebConfig.java
│   │   │           │   └── MultiTenantJpaConfig.java
│   │   │           │
│   │   │           ├── multitenancy/
│   │   │           │   ├── TenantContext.java
│   │   │           │   ├── TenantInterceptor.java
│   │   │           │   ├── TenantIdentifierResolver.java
│   │   │           │   ├── TenantConnectionProvider.java
│   │   │           │   └── TenantConstants.java
│   │   │           │
│   │   │           ├── employee/
│   │   │           │   ├── controller/
│   │   │           │   │   └── EmployeeController.java
│   │   │           │   ├── service/
│   │   │           │   │   ├── EmployeeService.java
│   │   │           │   │   └── EmployeeServiceImpl.java  # Contains if-else customizations
│   │   │           │   ├── repository/
│   │   │           │   │   └── EmployeeRepository.java
│   │   │           │   ├── entity/
│   │   │           │   │   └── Employee.java
│   │   │           │   └── dto/
│   │   │           │       ├── EmployeeDTO.java
│   │   │           │       ├── CreateEmployeeRequest.java
│   │   │           │       ├── UpdateEmployeeRequest.java
│   │   │           │       ├── ValidationResult.java
│   │   │           │       └── OnboardingResult.java
│   │   │           │
│   │   │           ├── leave/
│   │   │           │   ├── controller/
│   │   │           │   │   └── LeaveController.java
│   │   │           │   ├── service/
│   │   │           │   │   ├── LeaveService.java
│   │   │           │   │   └── LeaveServiceImpl.java  # Contains if-else customizations
│   │   │           │   ├── repository/
│   │   │           │   │   ├── LeaveRepository.java
│   │   │           │   │   └── LeaveBalanceRepository.java
│   │   │           │   ├── entity/
│   │   │           │   │   ├── Leave.java
│   │   │           │   │   └── LeaveBalance.java
│   │   │           │   └── dto/
│   │   │           │       ├── LeaveDTO.java
│   │   │           │       ├── LeaveBalanceDTO.java
│   │   │           │       ├── CreateLeaveRequest.java
│   │   │           │       ├── UpdateLeaveRequest.java
│   │   │           │       ├── LeaveApprovalRequest.java
│   │   │           │       ├── LeaveApprovalResponse.java
│   │   │           │       └── LeaveEligibilityResponse.java
│   │   │           │
│   │   │           ├── attendance/
│   │   │           │   ├── controller/
│   │   │           │   │   └── AttendanceController.java
│   │   │           │   ├── service/
│   │   │           │   │   ├── AttendanceService.java
│   │   │           │   │   └── AttendanceServiceImpl.java
│   │   │           │   ├── repository/
│   │   │           │   │   └── AttendanceRepository.java
│   │   │           │   ├── entity/
│   │   │           │   │   └── Attendance.java
│   │   │           │   └── dto/
│   │   │           │       ├── AttendanceDTO.java
│   │   │           │       ├── CreateAttendanceRequest.java
│   │   │           │       └── UpdateAttendanceRequest.java
│   │   │           │
│   │   │           ├── payroll/
│   │   │           │   ├── controller/
│   │   │           │   │   └── PayrollController.java
│   │   │           │   ├── service/
│   │   │           │   │   ├── PayrollService.java
│   │   │           │   │   └── PayrollServiceImpl.java
│   │   │           │   ├── repository/
│   │   │           │   │   └── PayrollRepository.java
│   │   │           │   ├── entity/
│   │   │           │   │   └── Payroll.java
│   │   │           │   └── dto/
│   │   │           │       ├── PayrollDTO.java
│   │   │           │       ├── CreatePayrollRequest.java
│   │   │           │       └── UpdatePayrollRequest.java
│   │   │           │
│   │   │           └── exception/
│   │   │               ├── GlobalExceptionHandler.java
│   │   │               ├── ResourceNotFoundException.java
│   │   │               └── ValidationException.java
│   │   │
│   │   └── resources/
│   │       ├── application.yml
│   │       └── db/
│   │           └── migration/
│   │               ├── V1__create_tenant_schemas.sql
│   │               ├── V2__create_employees_table.sql
│   │               ├── V3__create_leaves_table.sql
│   │               ├── V4__create_leave_balance_table.sql
│   │               ├── V5__create_attendance_table.sql
│   │               ├── V6__create_payroll_table.sql
│   │               └── V7__insert_sample_data.sql
│   │
│   └── test/
│       └── java/
│           └── com/
│               └── hrpayroll/
│                   ├── employee/
│                   │   └── EmployeeServiceTest.java
│                   └── leave/
│                       └── LeaveServiceTest.java
│
└── docker-compose.yml
```

---

## 11. IMPLEMENTATION GUIDELINES

### Key Points to Remember

1. **All tenant-specific logic is in the service layer** - Controllers remain clean and generic

2. **Every customization point follows the same pattern:**
   ```java
   public Result method(Params params) {
       String tenantId = TenantContext.getTenantId();

       if ("tenant_001".equals(tenantId)) {
           return tenant001Method(params);
       } else if ("tenant_002".equals(tenantId)) {
           return tenant002Method(params);
       } else if ("tenant_003".equals(tenantId)) {
           return tenant003Method(params);
       }

       return defaultMethod(params);
   }
   ```

3. **Each tenant's logic should be in private methods** - Keep the main method readable

4. **JSONB metadata field is used for tenant-specific data** - Don't add tenant-specific columns

5. **Service classes will be large** - This is intentional to demonstrate the problem

6. **No abstraction or inheritance** - Keep tenant logic inline to show code duplication

7. **Document the pain points** in code comments:
   - Lines of code per service
   - Number of if-else branches
   - Testing complexity
   - Risk of cross-tenant bugs

### Metrics to Track (for comparison)

When implementing, track these metrics:

| Metric | Description |
|--------|-------------|
| Total Lines of Code | Per service class |
| If-Else Branches | Number of tenant branches per method |
| Test Cases Required | Number of tests to cover all branches |
| Cyclomatic Complexity | Code complexity metric |
| Time to Add New Tenant | Effort to add tenant_004 |
| Files Modified for Change | Files touched when changing one tenant's logic |

### Testing Strategy

1. **Each tenant must be tested separately** - Create test configurations for each tenant
2. **Test default behavior** - Unknown tenants should get default logic
3. **Test edge cases** - Missing metadata, invalid data
4. **Document test coverage** - Show that all branches are tested

### Docker Setup

```yaml
# docker-compose.yml
version: '3.8'

services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_DB: hr_payroll_before
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data

  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/hr_payroll_before
    depends_on:
      - postgres

volumes:
  postgres_data:
```

---

## SUMMARY

This "before system" demonstrates the traditional approach to multi-tenant customization using if-else branching. The key characteristics are:

1. **Monolithic service classes** with all tenant logic embedded
2. **Hard-coded tenant identifiers** (tenant_001, tenant_002, tenant_003)
3. **No runtime flexibility** - adding a tenant requires code changes
4. **High testing overhead** - every branch must be tested
5. **Risk of regression** - changes to one tenant can affect others
6. **Poor separation of concerns** - core logic mixed with tenant-specific logic

This system will serve as a baseline comparison against the TABEPM architecture, which solves these problems through:
- Runtime binding resolution
- Extension point SDK with AOP
- Separate customization services per tenant
- No code changes needed for new tenants
- Clean separation between core and custom logic

---

**Document Version:** 1.0
**Created:** January 2026
**Purpose:** Context file for Claude Code to implement the "before system" backend

# TABEPM - Tenant-Aware Backend Extension Point Management

## Complete Documentation for POC Application

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Research Background](#2-research-background)
3. [System Architecture](#3-system-architecture)
4. [Core Concepts](#4-core-concepts)
5. [Services Overview](#5-services-overview)
6. [Multi-Tenancy Implementation](#6-multi-tenancy-implementation)
7. [Extension Point System](#7-extension-point-system)
8. [Customization Services](#8-customization-services)
9. [Database Schema](#9-database-schema)
10. [API Reference](#10-api-reference)
11. [Test Data & Credentials](#11-test-data--credentials)
12. [Deployment](#12-deployment)

---

## 1. Executive Summary

### What is TABEPM?

**TABEPM (Tenant-Aware Backend Extension Point Management)** is a proof-of-concept (POC) multi-tenant SaaS backend that demonstrates **deep tenant-specific customization** without requiring separate codebases per tenant.

### Key Innovation

Traditional multi-tenant systems offer:
- Feature flags (on/off)
- Configuration parameters
- Theme/branding customization

**TABEPM goes deeper by allowing:**
- Custom business logic injection per tenant
- Different validation rules per tenant
- Different approval workflows per tenant
- Different calculation algorithms per tenant

### The Problem We Solve

| Traditional Approach | TABEPM Approach |
|---------------------|-----------------|
| One-size-fits-all business logic | Tenant-specific business logic |
| Code changes for custom requirements | Runtime customization binding |
| Separate deployments per tenant | Single deployment, multiple behaviors |
| Configuration-only customization | Full logic replacement capability |

### POC Demonstration

This POC demonstrates a **Human Resource Management System** with:
- 3 different tenant organizations (TechCorp, HealthCare Inc, ManufacturingCo)
- 4 core services (Employee, Leave, Attendance, Payroll)
- 3 customization services (one per tenant)
- Different business rules per tenant for the same operations

---

## 2. Research Background

### Research Problem Statement

> **How can middleware components in multi-tenant architectures ensure safe, performant orchestration of heterogeneous microservice versions while enabling deep tenant-specific customization without configuration drift?**

### Research Context

This POC is part of a 4-member collaborative research project focusing on:

| Team Member | Focus Area |
|-------------|------------|
| **Backend Team** | Extension point framework, multi-tenant data isolation |
| **Middleware Team** | Version-aware schema validation, breaking change detection |
| **Frontend Team** | Micro-frontend architecture, tenant-specific UI customization |
| **Integration Team** | End-to-end workflow, policy management |

### Novel Contributions

1. **Embedded Schema Registry** - Lightweight OpenAPI spec storage with CI/CD integration
2. **Hybrid Version Negotiation** - URL + Header-based versioning with intelligent precedence
3. **Automated Breaking Change Detection** - Real-time OpenAPI-diff with deployment blocking
4. **Tenant-Driven Lifecycle Management** - Version deprecation based on actual usage
5. **Extension Point SDK** - AOP-based customization injection with fallback policies

### Research Questions Addressed

| RQ# | Question | POC Validation |
|-----|----------|----------------|
| RQ1 | Can embedded schema registry achieve <5ms validation latency? | Performance benchmarking |
| RQ2 | Does automated breaking change detection reduce incidents? | CI/CD integration testing |
| RQ3 | How does hybrid version negotiation impact migration? | Client flexibility testing |
| RQ4 | What's the optimal version retention policy? | Tenant lifecycle simulation |
| RQ5 | Can shadow mode policies achieve zero-downtime updates? | Policy hot-reload testing |

---

## 3. System Architecture

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                     Frontend (React/Next.js)                     │
│                   Tenant-specific UI customization               │
└────────────────────────────┬────────────────────────────────────┘
                             │
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                   Middleware Layer (Go) [Future]                 │
│     Version negotiation, Schema validation, Policy enforcement   │
└────────────────────────────┬────────────────────────────────────┘
                             │
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                      TABEPM Service (8085)                       │
│  Platform configuration, Extension point registry, Auth, Cache   │
└───┬───────────────────────┬───────────────────────────────┬─────┘
    │                       │                               │
    ▼                       ▼                               ▼
┌─────────┐         ┌─────────────┐                 ┌─────────────┐
│Employee │         │   Leave     │                 │ Attendance  │
│ Service │         │  Service    │                 │  Service    │
│ (8081)  │         │  (8082)     │                 │   (8083)    │
└────┬────┘         └──────┬──────┘                 └─────────────┘
     │                     │
     │    Extension        │    Extension
     │    Point Calls      │    Point Calls
     ▼                     ▼
┌─────────────────────────────────────────────────────────────────┐
│                   Customization Services                         │
│  ┌───────────┐    ┌───────────┐    ┌─────────────────┐         │
│  │ TechCorp  │    │HealthCare │    │ Manufacturing   │         │
│  │  (8091)   │    │  (8092)   │    │    (8093)       │         │
│  └───────────┘    └───────────┘    └─────────────────┘         │
└─────────────────────────────────────────────────────────────────┘
                             │
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                      Data Layer                                  │
│  ┌────────────┐                    ┌──────────────┐             │
│  │ PostgreSQL │                    │    Redis     │             │
│  │  (5432)    │                    │   (6379)     │             │
│  │            │                    │              │             │
│  │ • tabepm   │ Platform schema    │ • Sessions   │             │
│  │ • tenant_001│ TechCorp data     │ • EP Cache   │             │
│  │ • tenant_002│ HealthCare data   │ • Bindings   │             │
│  │ • tenant_003│ Manufacturing data│              │             │
│  └────────────┘                    └──────────────┘             │
└─────────────────────────────────────────────────────────────────┘
```

### Service Communication Flow

```
1. Client Request
   │
   ▼
2. TABEPM Service (Authentication & Tenant Resolution)
   │
   │  JWT Token with:
   │  - tenantId
   │  - customizationKey
   │  - role
   │
   ▼
3. Core Service (Employee/Leave/Attendance/Payroll)
   │
   │  @ExtensionPoint annotation triggers SDK
   │
   ▼
4. Extension Point SDK
   │
   │  a) Check if binding exists for tenant + extension point
   │  b) Fetch customization endpoint from cache/TABEPM
   │  c) Invoke customization service
   │
   ▼
5. Customization Service (TechCorp/HealthCare/Manufacturing)
   │
   │  Execute tenant-specific business logic
   │
   ▼
6. Response flows back through the chain
```

---

## 4. Core Concepts

### 4.1 Extension Points

**Definition**: A well-defined location in the code where tenant-specific logic can be injected.

**Characteristics**:
- Predefined by the SaaS provider
- Has input/output schema contracts
- Has execution mode (BEFORE, AFTER, REPLACE)
- Has fallback policy for failures

**Example**:
```java
@ExtensionPoint(
    key = "employee.validation.rules",
    mode = ExecutionMode.BEFORE,
    fallbackPolicy = FallbackPolicy.USE_DEFAULT
)
public ValidationResult validateEmployee(CreateEmployeeRequest request) {
    // Default validation logic
    return defaultValidation(request);
}
```

### 4.2 Customizations

**Definition**: External services that implement tenant-specific business logic for extension points.

**Characteristics**:
- Deployed as separate microservices
- Can be tenant-owned or provider-owned
- Has health check endpoints
- Has timeout and retry configuration

**Example**:
```java
// TechCorp's custom employee validation
@PostMapping("/api/customizations/employee/validation/execute")
public ResponseEntity<?> validateEmployee(@RequestBody Map<String, Object> request) {
    // TechCorp requires GitHub username
    String github = extractGithubUsername(request);
    if (github == null || github.isEmpty()) {
        return ResponseEntity.ok(Map.of(
            "success", true,
            "result", Map.of("valid", false, "errors", List.of("GitHub username required"))
        ));
    }
    return ResponseEntity.ok(Map.of("success", true, "result", Map.of("valid", true)));
}
```

### 4.3 Extension Bindings

**Definition**: The mapping between a tenant, an extension point, and a customization.

**Characteristics**:
- One binding per tenant per extension point
- Can be activated/deactivated
- Has priority for multiple bindings
- Has fallback policy override

**Database Model**:
```sql
CREATE TABLE tabepm.extension_bindings (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(50) NOT NULL,
    extension_point_key VARCHAR(100) NOT NULL,
    customization_id VARCHAR(100) NOT NULL,
    priority INT DEFAULT 0,
    is_active BOOLEAN DEFAULT TRUE,
    fallback_policy VARCHAR(50) DEFAULT 'USE_DEFAULT',
    CONSTRAINT uq_tenant_extension_point UNIQUE (tenant_id, extension_point_key)
);
```

### 4.4 Execution Modes

| Mode | Description | Use Case |
|------|-------------|----------|
| **BEFORE** | Customization runs before default logic | Validation, pre-processing |
| **AFTER** | Customization runs after default logic | Post-processing, enrichment |
| **REPLACE** | Customization completely replaces default | Full algorithm override |

### 4.5 Fallback Policies

| Policy | Behavior on Failure |
|--------|---------------------|
| **USE_DEFAULT** | Execute default method |
| **FAIL** | Throw exception, fail the request |
| **RETRY** | Retry once, then use default |
| **SKIP** | Return null/empty, skip processing |

---

## 5. Services Overview

### 5.1 TABEPM Service (Port 8085)

**Purpose**: Platform configuration and orchestration service.

**Responsibilities**:
- User authentication (JWT)
- Tenant registry management
- Extension point catalog
- Customization catalog
- Binding management
- Session customization resolution

**Key Endpoints**:
| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/v1/auth/login` | POST | User authentication |
| `/api/v1/auth/refresh` | POST | Token refresh |
| `/api/v1/tenants` | GET | List tenants |
| `/api/v1/extension-points` | GET | List extension points |
| `/api/v1/customizations` | GET | List customizations |
| `/api/v1/bindings` | GET/POST/DELETE | Manage bindings |
| `/api/v1/session/customizations/{key}` | GET | Get session customizations |

### 5.2 Employee Service (Port 8081)

**Purpose**: Employee management with customizable validation and onboarding.

**Extension Points**:
| Key | Mode | Description |
|-----|------|-------------|
| `employee.validation.rules` | BEFORE | Custom validation before employee creation |
| `employee.onboarding.workflow` | AFTER | Custom onboarding tasks after creation |

**Key Endpoints**:
| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/employees` | POST | Create employee (triggers validation EP) |
| `/api/employees/{id}` | GET | Get employee by ID |
| `/api/employees` | GET | List all employees |
| `/api/employees/{id}` | PUT | Update employee |
| `/api/employees/{id}` | DELETE | Delete employee |

### 5.3 Leave Service (Port 8082)

**Purpose**: Leave management with customizable balance calculation and approval workflows.

**Extension Points**:
| Key | Mode | Description |
|-----|------|-------------|
| `leave.balance.calculation` | REPLACE | Custom balance calculation |
| `leave.approval.workflow` | REPLACE | Custom approval workflow |
| `leave.eligibility.check` | BEFORE | Custom eligibility rules |

**Key Endpoints**:
| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/leaves` | POST | Create leave request |
| `/api/leaves/{id}` | GET | Get leave by ID |
| `/api/leaves` | GET | List all leaves |
| `/api/leaves/employee/{id}` | GET | Get leaves by employee |
| `/api/leaves/{id}/approve` | POST | Approve leave |
| `/api/leaves/{id}/reject` | POST | Reject leave |
| `/api/leaves/balance/{employeeId}` | GET | Get leave balances |
| `/api/leaves/balance/{employeeId}/{type}` | GET | Get specific balance |

### 5.4 Attendance Service (Port 8083)

**Purpose**: Attendance tracking (basic implementation for POC).

**Extension Points** (Future):
| Key | Mode | Description |
|-----|------|-------------|
| `attendance.checkin.validation` | BEFORE | Custom check-in validation |

### 5.5 Payroll Service (Port 8084)

**Purpose**: Payroll management (basic implementation for POC).

**Extension Points** (Future):
| Key | Mode | Description |
|-----|------|-------------|
| `payroll.calculation` | REPLACE | Custom payroll calculation |

---

## 6. Multi-Tenancy Implementation

### 6.1 Schema-Per-Tenant Isolation

Each tenant has their own PostgreSQL schema for complete data isolation:

```
PostgreSQL Database: sanratsdb
├── tabepm        (Platform configuration - shared)
├── tenant_001    (TechCorp data)
├── tenant_002    (HealthCare Inc data)
└── tenant_003    (ManufacturingCo data)
```

### 6.2 Tenant Context Propagation

**TenantContext** (ThreadLocal) holds tenant information for the current request:

```java
public class TenantContext {
    private static final ThreadLocal<TenantInfo> CURRENT_TENANT = new ThreadLocal<>();

    public static void setTenantId(String tenantId) { ... }
    public static String getTenantId() { ... }

    public static void setCustomizationKey(String key) { ... }
    public static String getCustomizationKey() { ... }

    public static void clear() { ... }
}
```

### 6.3 Request Flow

```
1. Request arrives with:
   - Header: Authorization: Bearer <JWT>
   - Header: X-Tenant-ID: tenant_001

2. TenantInterceptor extracts tenant from JWT/header
   TenantContext.setTenantId("tenant_001");
   TenantContext.setCustomizationKey("techcorp-v2");

3. TenantConnectionProvider switches PostgreSQL schema
   SET search_path TO tenant_001;

4. All queries execute against tenant's schema

5. Response sent, context cleared
   TenantContext.clear();
```

### 6.4 Hibernate Multi-Tenancy

```java
@Component
public class TenantConnectionProvider implements MultiTenantConnectionProvider<String> {

    @Override
    public Connection getConnection(String tenantIdentifier) throws SQLException {
        Connection connection = dataSource.getConnection();
        connection.createStatement().execute("SET search_path TO " + tenantIdentifier);
        return connection;
    }
}
```

---

## 7. Extension Point System

### 7.1 SDK Architecture

```
extension-point-sdk/
├── annotation/
│   ├── ExtensionPoint.java       # Method annotation
│   ├── ExecutionMode.java        # BEFORE, AFTER, REPLACE
│   └── FallbackPolicy.java       # USE_DEFAULT, FAIL, RETRY, SKIP
├── aspect/
│   └── ExtensionPointAspect.java # AOP interceptor
├── cache/
│   └── BindingCache.java         # Redis-backed binding cache
├── client/
│   └── TabepmClient.java         # HTTP client for TABEPM service
├── invoker/
│   └── CustomizationInvoker.java # HTTP invoker for customizations
└── model/
    ├── BindingInfo.java          # Binding information
    ├── CustomizationRequest.java # Request to customization
    ├── CustomizationResponse.java# Response from customization
    └── SessionCustomizations.java# All bindings for a session
```

### 7.2 AOP Aspect Flow

```java
@Around("@annotation(extensionPoint)")
public Object aroundExtensionPoint(ProceedingJoinPoint joinPoint,
                                   ExtensionPoint extensionPoint) throws Throwable {

    // 1. Check if SDK is enabled
    if (!properties.isEnabled()) {
        return joinPoint.proceed();
    }

    // 2. Get tenant context
    String customizationKey = TenantContext.getCustomizationKey();
    if (customizationKey == null) {
        return joinPoint.proceed();
    }

    // 3. Get binding for this extension point
    BindingInfo binding = getBinding(customizationKey, extensionPoint.key());
    if (binding == null) {
        return joinPoint.proceed();
    }

    // 4. Execute based on mode
    return switch (extensionPoint.mode()) {
        case BEFORE -> executeBeforeMode(joinPoint, binding);
        case AFTER -> executeAfterMode(joinPoint, binding);
        case REPLACE -> executeReplaceMode(joinPoint, binding);
    };
}
```

### 7.3 Customization Invocation

```java
public CustomizationResponse invoke(BindingInfo binding, Object[] args, Object defaultResult) {
    CustomizationRequest request = new CustomizationRequest();
    request.setExtensionPointKey(binding.getExtensionPointKey());
    request.setTenantId(TenantContext.getTenantId());
    request.setArguments(Arrays.asList(args));
    request.setDefaultResult(defaultResult);

    // HTTP POST to customization endpoint
    return webClient.post()
        .uri(binding.getServiceEndpoint())
        .bodyValue(request)
        .retrieve()
        .bodyToMono(CustomizationResponse.class)
        .timeout(Duration.ofMillis(binding.getTimeoutMs()))
        .block();
}
```

---

## 8. Customization Services

### 8.1 TechCorp Customizations (Port 8091)

**Tenant Profile**:
- Industry: Technology
- Focus: Developer productivity, unlimited PTO
- Special Requirements: GitHub integration

**Customizations Implemented**:

| Extension Point | Customization | Description |
|-----------------|---------------|-------------|
| `employee.validation.rules` | Tech Employee Validator | Requires GitHub username |
| `employee.onboarding.workflow` | Tech Onboarding | Creates GitHub account, assigns laptop |
| `leave.balance.calculation` | Unlimited PTO | 999 days entitlement, tracks usage |
| `leave.approval.workflow` | Project-Based Approval | Requires backup assignment |

**Leave Policy Details**:
```
Policy: Unlimited PTO
- Annual Leave: 999 days (unlimited)
- Sick Leave: 12 days
- Tracking: Usage tracked for analytics
- Approval: Requires project coverage backup
- UI Hint: "Unlimited PTO - Take the time you need!"
```

### 8.2 HealthCare Customizations (Port 8092)

**Tenant Profile**:
- Industry: Healthcare
- Focus: Compliance, HIPAA, multi-level approval
- Special Requirements: Medical license verification

**Customizations Implemented**:

| Extension Point | Customization | Description |
|-----------------|---------------|-------------|
| `employee.validation.rules` | License Validator | Requires medical license number |
| `employee.onboarding.workflow` | Healthcare Onboarding | HIPAA training, mentor assignment |
| `leave.balance.calculation` | Tenure-Based Leave | Accrual based on years of service |
| `leave.approval.workflow` | Committee Approval | Multi-level with HR committee for 5+ days |

**Leave Policy Details**:
```
Policy: Tenure-Based Accrual
- Base Allocation: 15 days
- Tenure Bonus: +1 day per year of service
- Max Carry-Over: 10 days
- Additional Types: MEDICAL (10 days)
- Approval Levels:
  1. Direct Manager
  2. Department Head
  3. HR Committee (for 5+ days)
```

### 8.3 Manufacturing Customizations (Port 8093)

**Tenant Profile**:
- Industry: Manufacturing
- Focus: Safety compliance, production scheduling
- Special Requirements: Safety certifications, shift management

**Customizations Implemented**:

| Extension Point | Customization | Description |
|-----------------|---------------|-------------|
| `employee.validation.rules` | Safety Validator | Requires OSHA certification |
| `employee.onboarding.workflow` | Manufacturing Onboarding | PPE issuance, safety training |
| `leave.balance.calculation` | Shift-Based Leave | Different allocation per shift |
| `leave.eligibility.check` | Production-Aware Check | Checks production schedule |

**Leave Policy Details**:
```
Policy: Shift-Based Allocation
- Day Shift: 18 days
- Evening Shift: 20 days
- Night Shift: 22 days (health consideration bonus)
- Additional Types: SHIFT_SWAP (5 days)
- Approval: Production-schedule aware
- Minimum Staffing: 80% required
```

---

## 9. Database Schema

### 9.1 Platform Schema (tabepm)

```sql
-- Tenant Registry
CREATE TABLE tabepm.tenants (
    tenant_id VARCHAR(50) PRIMARY KEY,
    tenant_name VARCHAR(255) NOT NULL,
    industry VARCHAR(100),
    schema_name VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(20) DEFAULT 'ACTIVE',  -- ACTIVE, INACTIVE, SUSPENDED
    plan_tier VARCHAR(50) DEFAULT 'STANDARD',  -- BASIC, STANDARD, ENTERPRISE
    customization_key VARCHAR(100) UNIQUE,
    config JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Extension Point Catalog
CREATE TABLE tabepm.extension_points (
    id SERIAL PRIMARY KEY,
    extension_point_key VARCHAR(100) UNIQUE NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    method_name VARCHAR(100),
    layer VARCHAR(50) DEFAULT 'BUSINESS_LOGIC',  -- BUSINESS_LOGIC, DATABASE, API
    execution_mode VARCHAR(20) NOT NULL,  -- BEFORE, AFTER, REPLACE
    description TEXT,
    input_schema JSONB,
    output_schema JSONB,
    default_timeout_ms INT DEFAULT 5000,
    is_active BOOLEAN DEFAULT TRUE
);

-- Customization Catalog
CREATE TABLE tabepm.customizations (
    customization_id VARCHAR(100) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    service_endpoint VARCHAR(500) NOT NULL,
    health_check_endpoint VARCHAR(500),
    supported_extension_points TEXT[] NOT NULL,
    version VARCHAR(20) DEFAULT '1.0.0',
    status VARCHAR(20) DEFAULT 'ACTIVE',
    owner_tenant_id VARCHAR(50),
    timeout_ms INT DEFAULT 5000,
    retry_count INT DEFAULT 1,
    config JSONB DEFAULT '{}',
    ui_hints JSONB DEFAULT '{}'
);

-- Binding Registry
CREATE TABLE tabepm.extension_bindings (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(50) NOT NULL,
    extension_point_key VARCHAR(100) NOT NULL,
    customization_id VARCHAR(100) NOT NULL,
    priority INT DEFAULT 0,
    is_active BOOLEAN DEFAULT TRUE,
    fallback_policy VARCHAR(50) DEFAULT 'USE_DEFAULT',
    conditions JSONB,
    CONSTRAINT uq_tenant_extension_point UNIQUE (tenant_id, extension_point_key)
);

-- User Authentication
CREATE TABLE tabepm.users (
    id SERIAL PRIMARY KEY,
    username VARCHAR(100) UNIQUE NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(50),
    role VARCHAR(50) NOT NULL,  -- SUPER_ADMIN, TENANT_ADMIN, USER
    is_active BOOLEAN DEFAULT TRUE
);

-- Audit Log
CREATE TABLE tabepm.audit_log (
    id BIGSERIAL PRIMARY KEY,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    action VARCHAR(20) NOT NULL,
    old_value JSONB,
    new_value JSONB,
    performed_by VARCHAR(100),
    performed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### 9.2 Tenant Schema (tenant_001, tenant_002, tenant_003)

Each tenant schema contains:

```sql
-- Employee Table
CREATE TABLE employees (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    department VARCHAR(100),
    position VARCHAR(100),
    hire_date DATE,
    salary DECIMAL(12, 2),
    status VARCHAR(20) DEFAULT 'ACTIVE',
    metadata JSONB DEFAULT '{}'
);

-- Leave Table
CREATE TABLE leave (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    days_count INT NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    reason TEXT,
    approved_by BIGINT,
    approved_at TIMESTAMP,
    rejection_reason TEXT,
    current_approval_level INT DEFAULT 0,
    required_approval_levels INT DEFAULT 1,
    metadata JSONB DEFAULT '{}'
);

-- Leave Balance Table
CREATE TABLE leave_balance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(50) NOT NULL,
    year INT NOT NULL,
    entitled_days INT DEFAULT 0,
    used_days INT DEFAULT 0,
    carried_over_days INT DEFAULT 0,
    pending_days INT DEFAULT 0,
    CONSTRAINT uq_balance UNIQUE (employee_id, leave_type, year)
);

-- Attendance Table
CREATE TABLE attendance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    check_in_time TIMESTAMP,
    check_out_time TIMESTAMP,
    work_date DATE NOT NULL,
    status VARCHAR(20) DEFAULT 'PRESENT',
    metadata JSONB DEFAULT '{}'
);

-- Payroll Table
CREATE TABLE payroll (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    pay_period_start DATE NOT NULL,
    pay_period_end DATE NOT NULL,
    base_salary DECIMAL(12, 2),
    deductions DECIMAL(12, 2) DEFAULT 0,
    bonuses DECIMAL(12, 2) DEFAULT 0,
    net_pay DECIMAL(12, 2),
    status VARCHAR(20) DEFAULT 'DRAFT'
);
```

---

## 10. API Reference

### 10.1 Authentication

**Login**:
```http
POST /api/v1/auth/login
Content-Type: application/json

{
    "username": "techcorp_admin",
    "password": "password123"
}
```

**Response**:
```json
{
    "success": true,
    "data": {
        "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
        "refreshToken": "eyJhbGciOiJIUzI1NiJ9...",
        "tokenType": "Bearer",
        "expiresIn": 86400,
        "customizationKey": "techcorp-v2",
        "user": {
            "userId": "2",
            "username": "techcorp_admin",
            "role": "TENANT_ADMIN"
        },
        "tenant": {
            "tenantId": "tenant_001",
            "tenantName": "TechCorp"
        }
    }
}
```

### 10.2 Leave Service Examples

**Get Leave Balances**:
```http
GET /api/leaves/balance/1?year=2026
Authorization: Bearer <token>
X-Tenant-ID: tenant_001
```

**Create Leave Request**:
```http
POST /api/leaves
Authorization: Bearer <token>
X-Tenant-ID: tenant_001
Content-Type: application/json

{
    "employeeId": 1,
    "leaveType": "ANNUAL",
    "startDate": "2026-03-10",
    "endDate": "2026-03-12",
    "reason": "Family vacation"
}
```

**Approve Leave**:
```http
POST /api/leaves/6/approve?approverId=2&approverName=admin
Authorization: Bearer <token>
X-Tenant-ID: tenant_001
```

### 10.3 Required Headers

| Header | Description | Required |
|--------|-------------|----------|
| `Authorization` | Bearer JWT token | Yes |
| `X-Tenant-ID` | Tenant identifier | Yes |
| `Content-Type` | application/json | For POST/PUT |

---

## 11. Test Data & Credentials

### 11.1 User Credentials

| Username | Password | Role | Tenant |
|----------|----------|------|--------|
| `superadmin` | `password123` | SUPER_ADMIN | (none) |
| `techcorp_admin` | `password123` | TENANT_ADMIN | tenant_001 |
| `techcorp_user` | `password123` | USER | tenant_001 |
| `healthcare_admin` | `password123` | TENANT_ADMIN | tenant_002 |
| `healthcare_user` | `password123` | USER | tenant_002 |
| `manufacturing_admin` | `password123` | TENANT_ADMIN | tenant_003 |
| `manufacturing_user` | `password123` | USER | tenant_003 |

### 11.2 Leave Types Per Tenant

| Tenant | Leave Types |
|--------|-------------|
| TechCorp (tenant_001) | ANNUAL, SICK |
| HealthCare (tenant_002) | ANNUAL, SICK, MEDICAL |
| Manufacturing (tenant_003) | ANNUAL, SICK, SHIFT_SWAP |

### 11.3 Test Data Summary

**TechCorp (Unlimited PTO)**:
| Employee | ANNUAL | SICK |
|----------|--------|------|
| 1 | 999 entitled, 5 used | 12 entitled, 1 used |
| 2 | 999 entitled, 10 used | 12 entitled, 0 used |
| 3 | 999 entitled, 2 used | 12 entitled, 3 used |

**HealthCare (Tenure-Based)**:
| Employee | ANNUAL | SICK | MEDICAL |
|----------|--------|------|---------|
| 1 | 25 entitled, 8 used | 15 entitled, 2 used | 10 entitled, 0 used |
| 2 | 20 entitled, 5 used | 15 entitled, 1 used | 10 entitled, 2 used |
| 3 | 22 entitled, 10 used | 15 entitled, 0 used | 10 entitled, 5 used |

**Manufacturing (Shift-Based)**:
| Employee | ANNUAL | SICK | SHIFT_SWAP |
|----------|--------|------|------------|
| 1 | 18 entitled, 4 used | 10 entitled, 0 used | 5 entitled, 2 used |
| 2 | 18 entitled, 6 used | 10 entitled, 1 used | 5 entitled, 0 used |
| 3 | 18 entitled, 3 used | 10 entitled, 2 used | 5 entitled, 1 used |

---

## 12. Deployment

### 12.1 Docker Compose

```bash
# Start all services
cd sanratsbe
docker-compose up -d

# Check status
docker-compose ps

# View logs
docker-compose logs -f tabepm-service
```

### 12.2 Service Ports

| Service | Port | Container Name |
|---------|------|----------------|
| PostgreSQL | 5432 | sanrats-postgres |
| Redis | 6379 | sanrats-redis |
| TABEPM Service | 8085 | sanrats-tabepm |
| Employee Service | 8081 | sanrats-employee |
| Leave Service | 8082 | sanrats-leave |
| Attendance Service | 8083 | sanrats-attendance |
| Payroll Service | 8084 | sanrats-payroll |
| TechCorp Customizations | 8091 | sanrats-techcorp |
| HealthCare Customizations | 8092 | sanrats-healthcare |
| Manufacturing Customizations | 8093 | sanrats-manufacturing |

### 12.3 Health Checks

All services expose health endpoints:
```
GET http://localhost:{port}/actuator/health
```

### 12.4 Database Connection

```
Host: localhost
Port: 5432
Database: sanratsdb
Username: postgres
Password: root
```

---

## Conclusion

TABEPM demonstrates that **deep tenant-specific customization** is achievable in a multi-tenant SaaS architecture without:
- Maintaining separate codebases per tenant
- Sacrificing data isolation
- Compromising system maintainability

The extension point pattern, combined with AOP interception and HTTP-based customization services, provides a flexible and scalable approach to meeting diverse tenant requirements while maintaining a single, deployable platform.

---

**Document Version**: 1.0
**Last Updated**: January 2026
**Authors**: SAN-RATS Research Team

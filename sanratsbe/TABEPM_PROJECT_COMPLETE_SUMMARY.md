# TABEPM Project - Complete Summary

**Project ID:** IT22347244  
**Student:** Shehan  
**Component:** Tenant-Aware Backend Extension Point Management (TABEPM)  
**Export Date:** January 18, 2026  
**Status:** 90% Complete (Phases 0-10 Done, Progress Presentation 1 Completed ✅)

---

## TABLE OF CONTENTS

1. [Executive Summary](#1-executive-summary)
2. [Problem Statement](#2-problem-statement)
3. [Research Context](#3-research-context)
4. [TABEPM Solution Architecture](#4-tabepm-solution-architecture)
5. [Implementation Phases](#5-implementation-phases)
6. [Technical Architecture Deep Dive](#6-technical-architecture-deep-dive)
7. [SDK Design & Language Portability](#7-sdk-design--language-portability)
8. [Demo Scenarios & Tenant Customizations](#8-demo-scenarios--tenant-customizations)
9. [Database Schema & Migrations](#9-database-schema--migrations)
10. [Development Journey & Key Decisions](#10-development-journey--key-decisions)
11. [Technical Challenges & Solutions](#11-technical-challenges--solutions)
12. [Project Files & Artifacts](#12-project-files--artifacts)
13. [Remaining Work](#13-remaining-work)
14. [Key Learnings & Principles](#14-key-learnings--principles)

---

## 1. EXECUTIVE SUMMARY

TABEPM (Tenant-Aware Backend Extension Point Management) is a framework that solves the **"Multi-Tenant Customization Paradox"** in SaaS systems. It enables different tenants to have completely different business logic at runtime without code changes or redeployment.

### Core Value Proposition
> "Same endpoint, same core service code, ZERO code changes - but completely different behavior per tenant through runtime binding management."

### Project Status Overview

```
╔════════════════════════════════════════════════════════════════════════════════╗
║                        TABEPM IMPLEMENTATION STATUS                             ║
╠════════════════════════════════════════════════════════════════════════════════╣
║                                                                                 ║
║   CORE IMPLEMENTATION: ██████████████████████████████████████████ 100%         ║
║                                                                                 ║
║   ✅ Phase 0:   Multi-tenancy Schema Switching          COMPLETE               ║
║   ✅ Phase 1:   TABEPM Database Schema                  COMPLETE               ║
║   ✅ Phase 2:   TABEPM Service Module                   COMPLETE               ║
║   ✅ Phase 2.5: Tenant Configuration System             COMPLETE               ║
║   ✅ Phase 3:   Extension Point SDK                     COMPLETE ⭐            ║
║   ✅ Phase 4:   Default Business Logic                  COMPLETE               ║
║   ✅ Phase 5:   Complete Integration                    COMPLETE               ║
║   ✅ Phase 6:   Customization Services                  COMPLETE               ║
║   ✅ Phase 7:   Frontend Configuration API              COMPLETE               ║
║   ✅ Phase 8-9: JWT Authentication                      COMPLETE               ║
║   ✅ Phase 10:  Middleware Integration Support          COMPLETE               ║
║                                                                                 ║
║   REMAINING WORK: ████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ 10%          ║
║                                                                                 ║
║   🔲 Phase 11:  Integration Testing                     PENDING                ║
║   🔲 Phase 12:  Production Readiness                    PENDING                ║
║                                                                                 ║
╚════════════════════════════════════════════════════════════════════════════════╝
```

---

## 2. PROBLEM STATEMENT

### The Multi-Tenant Customization Paradox

The Software as a Service (SaaS) model provides considerable advantages in efficiency and scalability by serving multiple clients (tenants) from a shared codebase. However, this model creates an issue known as the **"Multi-Tenant Customization Paradox"**:

- **Provider Goal:** Maintain a standardized, easy-to-manage core application
- **Tenant Need:** Deep customizations for unique operational workflows, UI preferences, business logic, and process automations

### Current Industry Problems

1. **Scattered Conditional Logic:** Developers embed complex tenant-specific conditions throughout the codebase
2. **Code Duplication:** Similar logic replicated across tenant variations
3. **Deployment Complexity:** Near-separate deployments for each tenant
4. **Maintenance Overhead:** Changes require testing across all tenant configurations
5. **Innovation Slowdown:** Risk-averse changes due to tenant-specific dependencies
6. **No Runtime Flexibility:** Customizations require code changes and redeployment

### What Current Solutions Lack

Despite adopting modular architectures like microservices and micro-frontends, significant challenges remain:

- No frameworks to dynamically compose and manage varied UI feature sets per tenant
- Difficulty incorporating tenant-specific backend behaviors without risking system integrity
- Limited automation for lifecycle management of diverse tenant configurations
- No support for tenants to define and execute unique business processes using combined core and custom functionalities

---

## 3. RESEARCH CONTEXT

### Integrated Four-Component System

TABEPM is part of a larger collaborative research project with four complementary components:

| Component | Student ID | Focus Area |
|-----------|------------|------------|
| **Micro-Frontend Management** | IT22891518 | Module Federation for UI customization |
| **TABEPM (Backend Extension Points)** | IT22347244 | Runtime business logic customization |
| **Middleware Control Plane** | IT22326690 | Core orchestration platform (Go) |
| **Workflow Management** | IT22004772 | BPMN orchestration for processes |

### Research Emphasis

- **Development-focused:** Solving developer pain points, not business applications
- **Architectural novelty:** Novel pattern for runtime customization without base code changes
- **Language agnostic:** Framework applicable across technology stacks
- **Tenant isolation:** Maintaining security and governance while enabling customization

### Target Domain

HR/Payroll Management System demonstrating multi-tenant customization across different business contexts.

---

## 4. TABEPM SOLUTION ARCHITECTURE

### What TABEPM Adds

TABEPM introduces two key additions to existing systems with **no modification to existing services**:

1. **TABEPM Management Service** (Port 8085)
   - Tenant Registry
   - Binding Management
   - Resolution API
   
2. **Extension Point SDK** (Library added to existing services)
   - `@ExtensionPoint` annotation
   - AOP Interceptor

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                    EXISTING SYSTEM                                   │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐              │
│  │  Employee    │  │    Leave     │  │  Attendance  │              │
│  │   Service    │  │   Service    │  │   Service    │              │
│  └──────────────┘  └──────────────┘  └──────────────┘              │
│         │                │                  │                       │
│         └────────────────┼──────────────────┘                       │
│                          │                                          │
│                          ▼                                          │
│                   ┌──────────────┐                                  │
│                   │  PostgreSQL  │                                  │
│                   └──────────────┘                                  │
└─────────────────────────────────────────────────────────────────────┘
                           +
┌─────────────────────────────────────────────────────────────────────┐
│                    TABEPM ADDS                                       │
│  ┌────────────────────────────┐  ┌────────────────────────────┐    │
│  │   TABEPM Management Service│  │    Extension Point SDK     │    │
│  │        (Port 8085)         │  │   (Library - added to      │    │
│  │   • Tenant Registry        │  │    existing services)      │    │
│  │   • Binding Management     │  │   • @ExtensionPoint        │    │
│  │   • Resolution API         │  │   • AOP Interceptor        │    │
│  └────────────────────────────┘  └────────────────────────────┘    │
└─────────────────────────────────────────────────────────────────────┘
```

### Core Concepts

| Concept | Description |
|---------|-------------|
| **Extension Point** | A named hook in business logic where customization can occur |
| **Customization** | A tenant-specific implementation for an extension point |
| **Binding** | The link between Tenant → Extension Point → Customization |
| **Execution Mode** | BEFORE, AFTER, or REPLACE - how customization interacts with default logic |

### Extension Point Execution Modes

| Mode | Behavior |
|------|----------|
| **BEFORE** | Customization modifies input, then default logic runs with modified input |
| **AFTER** | Default logic runs first, then customization modifies/enhances output |
| **REPLACE** | Customization completely replaces default logic |

---

## 5. IMPLEMENTATION PHASES

### Phase 0: Multi-tenancy Schema Switching ✅

**Deliverable:** `phase0-multitenancy.zip`

| Component | Description |
|-----------|-------------|
| TenantContext | ThreadLocal tenant storage |
| TenantFilter | HTTP filter for tenant resolution |
| TenantRoutingDataSource | Dynamic datasource routing |
| MultiTenantConfig | Spring configuration |

**Key Features:**
- Schema-per-tenant isolation
- Automatic schema switching based on X-Tenant-ID header
- Flyway migrations per tenant schema

---

### Phase 1: TABEPM Database Schema ✅

**Deliverable:** `phase1-tabepm-database.zip`

**Database Tables:**
```sql
tabepm.tenants                  -- Tenant registry
tabepm.extension_points         -- Extension point definitions
tabepm.customizations           -- Customization endpoint registry
tabepm.bindings                 -- Tenant → ExtensionPoint → Customization links
tabepm.configuration_defaults   -- Default configuration values
tabepm.configuration_overrides  -- Tenant-specific overrides
tabepm.users                    -- User management
tabepm.audit_log                -- Change tracking
```

**Migrations:** V1 through V12 Flyway migrations with seed data for 3 tenants

---

### Phase 2: TABEPM Service Module ✅

**Deliverable:** `phase2-tabepm-service-v2.zip`

**REST APIs:**

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/v1/tenants` | CRUD | Tenant management |
| `/api/v1/extension-points` | CRUD | Extension point management |
| `/api/v1/customizations` | CRUD | Customization management |
| `/api/v1/bindings` | CRUD | Binding management |
| `/api/v1/session/customizations/{key}` | GET | Session data for customization key |
| `/api/v1/resolve/{tenantId}/{extensionPointKey}` | GET | Resolve binding for extension point |

---

### Phase 2.5: Tenant Configuration System ✅

**Deliverable:** `phase2.5-tenant-configuration.zip`

**Features:**
- Configuration defaults management
- Tenant-specific configuration overrides
- Cascading resolution (tenant override > default)
- Type-safe configuration access (String, Integer, Boolean)

---

### Phase 3: Extension Point SDK ✅ ⭐

**Deliverable:** `phase3-extension-point-sdk-v2.zip`

**SDK Components (18 Java Files):**

```
extension-point-sdk/
├── annotation/
│   ├── ExtensionPoint.java          # @ExtensionPoint annotation
│   ├── ExecutionMode.java           # BEFORE, AFTER, REPLACE enum
│   └── FallbackPolicy.java          # USE_DEFAULT, SKIP, FAIL enum
│
├── aspect/
│   └── ExtensionPointAspect.java    # AOP interceptor (380 lines)
│
├── cache/
│   └── BindingCache.java            # Caffeine-based caching
│
├── client/
│   └── TabepmClient.java            # TABEPM API client (213 lines)
│
├── config/
│   ├── ExtensionPointAutoConfiguration.java
│   └── ExtensionPointSdkProperties.java
│
├── context/
│   ├── ExtensionContext.java        # Request context DTO
│   └── RequestContextHolder.java    # ThreadLocal header access
│
├── exception/
│   ├── CustomizationException.java
│   └── ExtensionPointException.java
│
├── invoker/
│   └── CustomizationInvoker.java    # HTTP client with circuit breaker (233 lines)
│
├── model/
│   ├── BindingInfo.java
│   ├── CustomizationRequest.java
│   ├── CustomizationResponse.java
│   └── SessionCustomizations.java
│
└── service/
    └── TenantConfigurationService.java
```

**SDK Configuration:**

```yaml
tabepm:
  sdk:
    enabled: true
    service-url: http://tabepm-service:8080
    timeout-ms: 5000
    cache:
      enabled: true
      max-size: 1000
      ttl-minutes: 5
    circuit-breaker:
      enabled: true
      failure-rate-threshold: 50
      wait-duration-ms: 30000
```

---

### Phase 4-5: Business Logic & Integration ✅

**Services with Extension Points:**

```java
@Service
public class EmployeeService {
    
    @ExtensionPoint(key = "employee.validation.rules", mode = BEFORE)
    public CreateEmployeeRequest validateEmployee(CreateEmployeeRequest request) {
        // Default validation
    }
    
    @ExtensionPoint(key = "employee.response.enrichment", mode = AFTER)
    public EmployeeResponse getEmployee(String id) {
        // Default retrieval
    }
}

@Service
public class LeaveService {
    
    @ExtensionPoint(key = "leave.balance.calculation", mode = REPLACE)
    public LeaveBalance calculateBalance(String employeeId) {
        // Default calculation
    }
}
```

---

### Phase 6: Customization Services ✅

**Tenant-Specific Services:**

| Tenant | Service | Endpoint | Purpose |
|--------|---------|----------|---------|
| TechCorp | TechCorp Validation | `/api/custom/techcorp/validate-employee` | Custom employee validation |
| HealthCare Inc | Compliance Service | `/api/custom/healthcare/compliance-check` | HIPAA compliance checks |
| ManufacturingCo | Safety Service | `/api/custom/manufacturing/safety-validation` | Safety requirement validation |

---

### Phase 7-9: Frontend Config & Authentication ✅

**JWT Claims Structure:**
```json
{
  "sub": "user_123",
  "tenantId": "tenant_001",
  "customizationKey": "techcorp-v2",
  "role": "ADMIN",
  "iat": 1704034800,
  "exp": 1704121200
}
```

**Components:**
- JwtTokenProvider - JWT generation and validation
- JwtAuthenticationFilter - Request filter for JWT
- AuthController - Login/validate endpoints
- SecurityConfig - Spring Security configuration

---

### Phase 10: Middleware Integration Support ✅

**New API Endpoint:** `POST /api/v1/bindings/validate-access`

Validates if a tenant has access to a list of customizations. Used by Go middleware for route-level access control.

**Request:**
```json
{
  "tenantId": "tenant_001",
  "customizationIds": ["techcorp-employee-validation", "techcorp-leave-balance"]
}
```

**Response:**
```json
{
  "success": true,
  "data": {
    "authorized": true,
    "tenantId": "tenant_001",
    "bindings": [...],
    "requestedCount": 1,
    "authorizedCount": 1
  }
}
```

---

## 6. TECHNICAL ARCHITECTURE DEEP DIVE

### TABEPM Management Service Components

```
┌─────────────────────────────────────────────────────────────────────┐
│                 TABEPM MANAGEMENT SERVICE                            │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐     │
│  │ Tenant Registry │  │ Extension Point │  │  Customization  │     │
│  │                 │  │    Registry     │  │    Registry     │     │
│  │ • tenant_001    │  │ • employee.     │  │ • techcorp-     │     │
│  │ • tenant_002    │  │   validation    │  │   validation    │     │
│  │ • tenant_003    │  │ • leave.balance │  │ • healthcare-   │     │
│  │ • schemas       │  │ • leave.approval│  │   validation    │     │
│  │ • customization │  │ • modes         │  │ • endpoints     │     │
│  │   Keys          │  │ • timeouts      │  │ • health checks │     │
│  └─────────────────┘  └─────────────────┘  └─────────────────┘     │
│                                                                      │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐     │
│  │ Binding Manager │  │Resolution Engine│  │   Cache Layer   │     │
│  │                 │  │                 │  │                 │     │
│  │ tenant ↔        │  │ • Lookup        │  │ • Redis         │     │
│  │ extension ↔     │  │ • Fallback      │  │ • TTL: 30 min   │     │
│  │ customization   │  │ • Priority      │  │ • Invalidation  │     │
│  └─────────────────┘  └─────────────────┘  └─────────────────┘     │
│                                                                      │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │              Multi-tenant Database (PostgreSQL)               │  │
│  │  public/tabepm schema: tenants, extension_points,             │  │
│  │                        customizations, bindings               │  │
│  │  tenant_001 schema: TechCorp business data                    │  │
│  │  tenant_002 schema: HealthCare business data                  │  │
│  │  tenant_003 schema: Manufacturing business data               │  │
│  └───────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────┘
```

### Runtime Flow Sequence

```
1. Request arrives with X-Tenant-ID header
2. SDK intercepts @ExtensionPoint annotated method
3. SDK queries TABEPM Service for binding resolution
4. TABEPM checks Redis cache, then PostgreSQL if needed
5. Returns binding info (customization URL, mode, timeout)
6. SDK executes based on mode:
   - BEFORE: Call customization → Call default with modified input
   - AFTER: Call default → Call customization with result
   - REPLACE: Call customization only (skip default)
7. Handle fallback if customization fails
8. Return final result to caller
```

---

## 7. SDK DESIGN & LANGUAGE PORTABILITY

### The Critical Architectural Decision

**Problem Identified:** Initial SDK-based approach risked making the framework language-specific, limiting reusability across technology stacks.

**Solution:** Hybrid approach (Option 3) with thin language-specific SDKs wrapping portable HTTP clients.

### Three-Layer Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│              SDK THREE-LAYER ARCHITECTURE                            │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  LAYER 1: INTERCEPTION (Language-Specific - 34%)                    │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │  Java: @ExtensionPoint + Spring AOP                           │  │
│  │  Python: @decorator                                           │  │
│  │  Node.js: Higher-Order Functions                              │  │
│  │  Go: Middleware pattern                                       │  │
│  │  C#: Attributes + Interceptors                                │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                           │                                          │
│                           ▼                                          │
│  LAYER 2: RESOLUTION & CACHING (Language-Agnostic - 33%)            │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │  HTTP GET → TABEPM Service                                    │  │
│  │  JSON Response → Parse bindings                               │  │
│  │  Local Cache → Store for performance                          │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                           │                                          │
│                           ▼                                          │
│  LAYER 3: CUSTOMIZATION INVOCATION (Language-Agnostic - 33%)        │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │  HTTP POST → Customization Service                            │  │
│  │  JSON Body: { context, payload, previousResults }             │  │
│  │  JSON Response: { success, result, error }                    │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                                                                      │
│  ═══════════════════════════════════════════════════════════════    │
│  KEY INSIGHT: The SDK is NOT the architecture.                      │
│  The architecture is HTTP protocols and JSON schemas.               │
│  ═══════════════════════════════════════════════════════════════    │
└─────────────────────────────────────────────────────────────────────┘
```

### Language Portability Summary

**66% of the SDK is language-agnostic** - portable to any language with an HTTP client.

| Layer | Language-Specific | Portable |
|-------|-------------------|----------|
| Interception | ✅ 34% | |
| Resolution | | ✅ 33% |
| Invocation | | ✅ 33% |

---

## 8. DEMO SCENARIOS & TENANT CUSTOMIZATIONS

### Demonstration Flow (Progress Presentation 1)

**Duration:** ~5-6 minutes total
- Demo Flow Slides: 1.5 minutes (5 slides)
- Postman Demo: 3-4 minutes
- Q&A: ~5 minutes

### Leave Balance Calculation - Three Tenant Scenarios

#### TechCorp (tenant_001) - Unlimited PTO
- **Policy:** Unlimited paid time off
- **Result:** 999 days balance
- **Extension Point:** `leave.balance.calculation`
- **Mode:** REPLACE

#### HealthCare Inc (tenant_002) - Tenure-Based
- **Policy:** Base 15 days + tenure bonus
- **Calculation:** `15 + min(years_of_service, 3) = 18 days` (for 3+ year employee)
- **Extension Point:** `leave.balance.calculation`
- **Mode:** REPLACE

#### ManufacturingCo (tenant_003) - Shift-Based
- **Policy:** Day shift: 18 days, Night shift: 22 days
- **Result:** 18 days (day shift employee) or 22 days (night shift)
- **Extension Point:** `leave.balance.calculation`
- **Mode:** REPLACE

### Employee Validation - BEFORE Mode Demo

```
Request Flow:
1. POST /api/employees with employee data
2. SDK intercepts at @ExtensionPoint("employee.validation.rules", mode=BEFORE)
3. Customization modifies/validates input
4. Default validation runs with modified input
5. Employee created
```

---

## 9. DATABASE SCHEMA & MIGRATIONS

### Migration Files (V1-V12)

| Migration | Purpose |
|-----------|---------|
| V1 | Initial tenants table |
| V2 | Extension points table |
| V3 | Customizations table |
| V4 | Bindings table |
| V5 | Configuration defaults |
| V6 | Configuration overrides |
| V7 | Users table |
| V8 | Audit log |
| V9 | Leave balance table updates |
| V10-V12 | Additional refinements |

### Core Tables

**employees (per-tenant schema)**
```sql
CREATE TABLE employees (
    id UUID PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    department VARCHAR(100),
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

**leave_balance (per-tenant schema)**
```sql
CREATE TABLE leave_balance (
    id UUID PRIMARY KEY,
    employee_id UUID REFERENCES employees(id),
    leave_type VARCHAR(50) NOT NULL,
    year INTEGER NOT NULL,
    entitled_days INTEGER DEFAULT 0,
    used_days INTEGER DEFAULT 0,
    carried_over_days INTEGER DEFAULT 0,
    pending_days INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

---

## 10. DEVELOPMENT JOURNEY & KEY DECISIONS

### Conversation 1: Architecture Review (Dec 2, 2024)

**Focus:** SDK architectural options for language portability

**Critical Decision:** Evaluated three approaches:
1. **Option 1 (SDK delegates to middleware)** - Language-specific limitation
2. **Option 2 (HTTP-First, SDK-Optional)** - Raw but portable
3. **Option 3 (Hybrid - SELECTED)** - Best of both worlds

**Outcome:** Selected Option 3 for clean developer experience + architectural portability

---

### Conversation 2: Architecture Visualization (Dec 4, 2024)

**Focus:** Creating high-level diagrams for all four components

**Deliverables:**
- Overall system architecture diagram
- TABEPM runtime flow with extension point resolution
- Internal TABEPM component structure
- Three execution modes visualization (BEFORE, AFTER, REPLACE)

---

### Conversation 3: Implementation & Bug Fixing (Dec 31, 2024)

**Focus:** Resolving technical implementation issues

**Issues Resolved:**
- Java 23 compatibility with Maven and Mockito
- DTO metadata field type mismatches (`Map<String, Object>` vs `String`)
- Date field type corrections (`LocalDate` vs `String`)
- Flyway migration checksum mismatches
- Database schema alignment with Java entities
- UUID primary key implementation
- NULL tenant IDs for SUPER_ADMIN users
- BCrypt password hashing implementation
- JWT Base64 encoding issues

---

### Conversation 4: Progress Presentation Preparation (Jan 5, 2026)

**Focus:** Creating presentation content for Progress Presentation 1

**Deliverables:**
- Slide content following academic rubric
- Development-focused messaging (not business-focused)
- Novelty emphasis on architectural pattern
- User requirements addressed section

---

### Conversation 5: Reference Documentation (Jan 18, 2026)

**Focus:** Post-presentation documentation and cleanup

**Activities:**
- Created comprehensive reference guide
- Identified and fixed SQL demo script discrepancies
- Aligned demo data with actual database schema
- Documented all presentation materials

---

## 11. TECHNICAL CHALLENGES & SOLUTIONS

### Challenge 1: Mockito + Java 23 Compatibility

**Problem:** Mockito subclass injection failed with Java 23

**Solution:** Updated POM with specific configuration:
```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration>
        <argLine>
            --add-opens java.base/java.lang=ALL-UNNAMED
            --add-opens java.base/java.util=ALL-UNNAMED
        </argLine>
    </configuration>
</plugin>
```

### Challenge 2: NULL Tenant IDs for SUPER_ADMIN

**Problem:** User entity marked `tenantId` as non-nullable, but SUPER_ADMIN users have NULL tenant IDs

**Solution:** Updated AuthService to handle NULL tenant IDs:
```java
if (user.getTenantId() != null) {
    claims.put("tenantId", user.getTenantId().toString());
} else {
    claims.put("tenantId", null);
}
```

### Challenge 3: JWT Secret Key Encoding

**Problem:** Invalid Base64 characters in JWT secret key caused token generation failures

**Solution:** Use proper Base64-encoded secret key:
```properties
jwt.secret=dGhpcyBpcyBhIHZlcnkgbG9uZyBzZWNyZXQga2V5IGZvciBqd3QgdG9rZW4gZ2VuZXJhdGlvbg==
```

### Challenge 4: Database Schema Misalignment

**Problem:** Entity classes expected columns that didn't exist in database

**Solution:** Created comprehensive migration to align schema with entities, including:
- Converting primary keys from SERIAL to UUID
- Adding missing columns (`full_name`, `status`, etc.)
- Fixing column types

---

## 12. PROJECT FILES & ARTIFACTS

### Project Documentation

| File | Description |
|------|-------------|
| `Problem.txt` | Core problem statement |
| `POC.txt` | Proof of concept overview |
| `POC_structure.txt` | Complete project file structure |
| `TABEPM_IMPLEMENTATION_PLAN.md` | Initial implementation plan |
| `TABEPM_IMPLEMENTATION_PLAN_V2.md` | Updated plan with phases |
| `TABEPM_IMPLEMENTATION_PLAN_V2_1.md` | Minor refinements |
| `TABEPM_IMPLEMENTATION_PLAN_V3.md` | Final plan with completion status |
| `TABEPM_CONSOLIDATED_GUIDE.md` | Comprehensive technical guide |
| `TABEPM_Progress_Presentation_1_Guide.md` | Presentation reference document |
| `TABEPM_SDK_Architecture_Specification.docx` | SDK architecture specification |

### Proposal Documents

| File | Component |
|------|-----------|
| `IT22891518_Proposal_Draft_1.pdf` | Micro-Frontend Management |
| `IT22004772_Proposal_Draft_1.pdf` | Workflow Management |
| `IT22347244_Proposal_Draft.pdf` | TABEPM (this component) |
| `IT22326690_Proposal_Draft_2.pdf` | Core Customization Platform |

### Codebase Structure

```
san-rats/
├── middleware/              # Go middleware (IT22326690)
│   ├── cmd/server/
│   ├── internal/gateway/
│   ├── pkg/
│   └── policies/
│
├── sanrats/                 # Frontend (React)
│   └── src/
│
└── sanratsbe/               # Backend services (Spring Boot)
    ├── employee-service/
    ├── leave-service/
    ├── attendance-service/
    ├── payroll-service/
    ├── tabepm-service/
    └── extension-point-sdk/
```

---

## 13. REMAINING WORK

### Phase 11: Integration Testing (PENDING)

- End-to-end testing across all tenant scenarios
- Performance testing under load
- Circuit breaker behavior validation
- Cache invalidation testing
- Failure scenario testing

### Phase 12: Production Readiness (PENDING)

- Security hardening
- Monitoring and alerting setup
- Documentation finalization
- Deployment automation
- Production configuration

---

## 14. KEY LEARNINGS & PRINCIPLES

### Architectural Insights

1. **Language Portability Pattern:** Two-layer pattern where language-specific wrappers (Java annotations, Python decorators) delegate to language-agnostic HTTP clients
2. **Extension Points with Three Modes:** BEFORE, AFTER, REPLACE provide flexible customization without compromising base system integrity
3. **Binding Registry Pattern:** Enables efficient runtime resolution while maintaining tenant isolation
4. **The SDK is NOT the architecture** - The architecture is HTTP protocols and JSON schemas

### Development Practices

1. **Database Schema Alignment:** Entity classes and migrations must stay synchronized
2. **Nullable Fields:** Handle edge cases like SUPER_ADMIN with NULL tenant IDs
3. **Error Analysis:** Comprehensive logging essential for troubleshooting complex multi-tenant scenarios
4. **Iterative Refinement:** Implementation plans evolved from V1 to V3 based on practical challenges

### Technical Stack

- **Backend:** Spring Boot 3.x, Java 23
- **Database:** PostgreSQL with schema-per-tenant
- **Caching:** Redis for extension point resolution
- **Resilience:** Caffeine local cache, Resilience4j circuit breaker
- **Security:** JWT authentication with BCrypt password hashing
- **Migrations:** Flyway for database version control

---

## APPENDIX: Key Code References

### @ExtensionPoint Annotation Usage

```java
@ExtensionPoint(
    key = "leave.balance.calculation",
    mode = ExecutionMode.REPLACE,
    fallback = FallbackPolicy.USE_DEFAULT,
    timeout = 5000
)
public LeaveBalance calculateBalance(String employeeId) {
    // Default implementation
    return leaveRepository.getBalance(employeeId);
}
```

### Binding Resolution Request

```http
GET /api/v1/resolve/tenant_001/leave.balance.calculation
X-Tenant-ID: tenant_001
Authorization: Bearer <jwt-token>
```

### Customization Invocation

```http
POST /api/custom/techcorp/calculate-leave-balance
Content-Type: application/json

{
  "context": {
    "tenantId": "tenant_001",
    "extensionPointKey": "leave.balance.calculation",
    "timestamp": "2026-01-18T10:00:00Z"
  },
  "payload": {
    "employeeId": "emp_123"
  },
  "previousResults": null
}
```

---

**Document Generated:** January 18, 2026  
**Total Conversations Analyzed:** 5  
**Project Phase:** Progress Presentation 1 Complete, Preparing for Final Implementation

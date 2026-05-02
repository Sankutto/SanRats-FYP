# TABEPM Component Summary

**Component:** Tenant-Aware Backend Extension Point Management (TABEPM)  
**Owner:** IT22347244 - Shehan  
**Part of:** SAN-RATS Multi-Tenant SaaS Customization Research Project

---

## What is TABEPM?

TABEPM is a **backend framework** that enables different tenants (customers) in a multi-tenant SaaS application to have **completely different business logic** at specific points in the code — **without modifying the core codebase** and **without redeployment**.

---

## The Problem It Solves

In traditional multi-tenant systems, supporting different business rules per tenant leads to:

```java
// ❌ Traditional approach - "if-else hell"
public int calculateLeaveBalance(Employee emp) {
    if (tenant.equals("TechCorp")) {
        return 999; // Unlimited PTO
    } else if (tenant.equals("HealthCare")) {
        return 10 + (emp.getYearsOfService() * 2); // Tenure-based
    } else if (tenant.equals("Manufacturing")) {
        return emp.getShift().equals("NIGHT") ? 22 : 18; // Shift-based
    } else {
        return 20; // Default
    }
}
```

This becomes **unmaintainable** with hundreds of tenants.

---

## How TABEPM Solves It

### 1. Extension Points (The "Where")

Developers mark methods that can be customized:

```java
@ExtensionPoint(key = "leave.balance.calculation", mode = REPLACE)
public int calculateLeaveBalance(Employee emp) {
    return 20; // Default logic - clean, simple
}
```

### 2. Customization Services (The "What")

Tenant-specific logic lives in **separate microservices**:

- `http://techcorp-customization:8091/calculate-balance` → Returns 999
- `http://healthcare-customization:8092/calculate-balance` → Returns tenure-based
- `http://manufacturing-customization:8093/calculate-balance` → Returns shift-based

### 3. Bindings (The "Who → What")

Runtime configuration that links tenants to customizations:

| Tenant | Extension Point | Customization Service |
|--------|-----------------|----------------------|
| TechCorp | leave.balance.calculation | techcorp-service |
| HealthCare | leave.balance.calculation | healthcare-service |
| Manufacturing | leave.balance.calculation | manufacturing-service |

**Bindings are data, not code** — change them anytime without deployment!

---

## Three Execution Modes

| Mode | What Happens | Example Use Case |
|------|--------------|------------------|
| **BEFORE** | Customization runs first → modifies input → core runs | Validation, data enrichment |
| **AFTER** | Core runs first → customization modifies output | Formatting, post-processing |
| **REPLACE** | Customization completely replaces core logic | Different calculation formulas |

---

## Runtime Flow (Simplified)

```
1. Request arrives with header: X-Customization-ID: "techcorp-v2"
                                        │
2. SDK intercepts @ExtensionPoint method
                                        │
3. SDK asks TABEPM: "Any binding for techcorp-v2 + leave.balance.calculation?"
                                        │
4. TABEPM returns: "Yes → call http://techcorp:8091/calculate-balance"
                                        │
5. SDK calls customization service via HTTP
                                        │
6. Result returned (999 days for TechCorp's unlimited PTO)
```

---

## Key Components

| Component | Purpose |
|-----------|---------|
| **TABEPM Service** | Central registry for tenants, extension points, customizations, and bindings |
| **Extension Point SDK** | Library added to business services; intercepts and routes to customizations |
| **Customization Services** | External HTTP services with tenant-specific logic |
| **Binding Registry** | Database table mapping tenant → extension point → customization |

---

## What Makes It Novel?

1. **Zero Code Changes** — Add new tenant customizations by creating bindings, not code
2. **Runtime Flexibility** — Change which customization a tenant uses without redeployment
3. **Clean Core Codebase** — No if-else conditionals; core code stays tenant-agnostic
4. **Language Agnostic** — Customization services can be written in any language (HTTP/JSON protocol)
5. **Three Execution Modes** — Fine-grained control over how customizations interact with core logic

---

## One-Line Summary

> **TABEPM enables runtime, per-tenant customization of business logic through declarative extension points and external customization services, eliminating conditional logic from the core codebase.**

---

## Architecture Diagram (Simple)

```
┌─────────────────────────────────────────────────────────────┐
│                      Business Service                        │
│                                                              │
│   @ExtensionPoint("leave.balance.calculation")              │
│   public int calculateLeaveBalance() { return 20; }         │
│                           │                                  │
│                    SDK Intercepts                            │
│                           │                                  │
└───────────────────────────┼──────────────────────────────────┘
                            │
              ┌─────────────┴─────────────┐
              │                           │
              ▼                           ▼
    ┌─────────────────┐         ┌─────────────────────┐
    │  TABEPM Service │         │ Customization       │
    │                 │         │ Services            │
    │  • Bindings     │────────▶│                     │
    │  • Resolution   │         │ • TechCorp (8091)   │
    │  • Caching      │         │ • HealthCare (8092) │
    └─────────────────┘         │ • Manufacturing     │
                                └─────────────────────┘
```

---

## Demo Scenario

**Same API endpoint, same code, different results per tenant:**

| Tenant | GET /api/leaves/balance/1 | Result |
|--------|---------------------------|--------|
| TechCorp | X-Customization-ID: techcorp-v2 | 999 days (Unlimited PTO) |
| HealthCare | X-Customization-ID: healthcare-v1 | 18 days (Tenure-based) |
| Manufacturing | X-Customization-ID: manufacturing-v1 | 22 days (Night shift bonus) |

---

*For detailed implementation, see TABEPM_Progress_Presentation_1_Guide.md*

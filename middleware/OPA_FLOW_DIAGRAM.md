# OPA Integration Flow Diagram

## System Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                         Client Request                               │
│                    (with X-Tenant-ID header)                         │
└────────────────────────────────┬────────────────────────────────────┘
                                 │
                                 ▼
                    ┌────────────────────────┐
                    │   Gin HTTP Server      │
                    └────────────┬───────────┘
                                 │
                                 ▼
                    ┌────────────────────────┐
                    │  Request ID Middleware │ (Generate UUID)
                    └────────────┬───────────┘
                                 │
                                 ▼
                    ┌────────────────────────┐
                    │  Tenant Middleware     │ (Extract tenant_id)
                    └────────────┬───────────┘
                                 │
                                 ▼
        ┌────────────────────────────────────────────┐
        │         OPA Route Policy Middleware         │
        │  ┌──────────────────────────────────────┐  │
        │  │ 1. Get tenant_id from context        │  │
        │  │ 2. Create PolicyInput                │  │
        │  │ 3. Call OPA: tenant/route/allow      │  │
        │  │ 4. Check result.Allowed              │  │
        │  └──────────────────────────────────────┘  │
        └────────────┬───────────────────────────────┘
                     │
                     ├─── Denied ──► 403 Forbidden
                     │                (with reason)
                     │
                     ▼ Allowed
        ┌────────────────────────────────────────────┐
        │    OPA Extension Policy Middleware          │
        │  (Optional - for specific extensions)       │
        │  ┌──────────────────────────────────────┐  │
        │  │ 1. Get tenant_id from context        │  │
        │  │ 2. Check extension (e.g., CB, RL)    │  │
        │  │ 3. Call OPA: tenant/extension/allow  │  │
        │  │ 4. Cache result in context           │  │
        │  └──────────────────────────────────────┘  │
        └────────────┬───────────────────────────────┘
                     │
                     ├─── Denied ──► 403 Forbidden
                     │                (extension not available)
                     │
                     ▼ Allowed
        ┌────────────────────────────────────────────┐
        │         Reverse Proxy Handler               │
        │  ┌──────────────────────────────────────┐  │
        │  │ 1. Find route configuration          │  │
        │  │ 2. Select backend (load balancer)    │  │
        │  │ 3. Check extension access if needed: │  │
        │  │    - Circuit breaker enabled?        │  │
        │  │    - Rate limiting enabled?          │  │
        │  │    - Caching enabled?                │  │
        │  │ 4. Forward request to backend        │  │
        │  └──────────────────────────────────────┘  │
        └────────────┬───────────────────────────────┘
                     │
                     ▼
        ┌────────────────────────────────────────────┐
        │            Backend Service                  │
        └────────────┬───────────────────────────────┘
                     │
                     ▼
        ┌────────────────────────────────────────────┐
        │            Response to Client               │
        └────────────────────────────────────────────┘
```

## OPA Policy Evaluation Flow

```
┌─────────────────────────────────────────────────────────────┐
│                    Policy Evaluation                         │
└───────────────────────────┬─────────────────────────────────┘
                            │
                            ▼
            ┌───────────────────────────────┐
            │   Create PolicyInput          │
            │   {                           │
            │     tenant_id: "tenant-123"   │
            │     path: "/api/users"        │
            │     method: "GET"             │
            │     action: "access_route"    │
            │     resource: "/api/users"    │
            │   }                           │
            └───────────────┬───────────────┘
                            │
                            ▼
            ┌───────────────────────────────┐
            │   Load Rego Policies          │
            │   - tenant_extension.rego     │
            │   - tenant_route.rego         │
            └───────────────┬───────────────┘
                            │
                            ▼
            ┌───────────────────────────────┐
            │   Evaluate Policy             │
            │   data.tenant.route.allow     │
            └───────────────┬───────────────┘
                            │
              ┌─────────────┴──────────────┐
              │                            │
              ▼ Match                      ▼ No Match
    ┌─────────────────────┐      ┌────────────────────┐
    │   Policy Allows     │      │   Policy Denies    │
    │   {                 │      │   {                │
    │     allowed: true   │      │     allowed: false │
    │     reason: "..."   │      │     reason: "..."  │
    │   }                 │      │   }                │
    └─────────┬───────────┘      └────────┬───────────┘
              │                           │
              ▼ Return                    ▼ Return
    ┌─────────────────────┐      ┌────────────────────┐
    │  Continue Request   │      │  403 Forbidden     │
    └─────────────────────┘      └────────────────────┘
```

## Tenant Tier System

```
┌────────────────────────────────────────────────────────────┐
│                    Tenant Tier Hierarchy                    │
└────────────────────────────────────────────────────────────┘

    Free Tier
    ├─ Extensions: compression, cors
    ├─ Routes: /health, /metrics, /api/v1/public/*
    └─ Use Case: Trial users, public access

         │ Upgrade
         ▼

    Basic Tier
    ├─ Extensions: + authentication, rate_limiting
    ├─ Routes: + /api/v1/users/*, /api/v1/data/*
    └─ Use Case: Small businesses, authenticated APIs

         │ Upgrade
         ▼

    Pro Tier
    ├─ Extensions: + load_balancing, caching
    ├─ Routes: + /api/v1/analytics/*, /api/v1/reports/*
    └─ Use Case: Medium enterprises, advanced features

         │ Upgrade
         ▼

    Enterprise Tier
    ├─ Extensions: + circuit_breaker, monitoring
    ├─ Routes: + /api/v1/admin/*, /api/v1/tenants/*
    └─ Use Case: Large enterprises, full control
```

## Extension Point Decision Tree

```
                    Extension Check
                         │
                         ▼
            ┌────────────────────────┐
            │  Get Tenant Tier       │
            └────────┬───────────────┘
                     │
        ┌────────────┼────────────┐
        │            │            │
        ▼            ▼            ▼
    ┌─────┐      ┌─────┐      ┌─────┐
    │Free │      │Basic│      │ Pro │
    └──┬──┘      └──┬──┘      └──┬──┘
       │            │            │
       ▼            ▼            ▼
    ┌──────────┐ ┌──────────┐ ┌──────────┐
    │2 exts    │ │4 exts    │ │6 exts    │
    │cors      │ │+ auth    │ │+ cache   │
    │compress  │ │+ ratelim │ │+ loadbal │
    └──────────┘ └──────────┘ └──────────┘

                     │
                     ▼ Enterprise
              ┌─────────────┐
              │ 8 extensions│
              │ + circuit_br│
              │ + monitoring│
              └─────────────┘

                     │
                     ▼
          ┌──────────────────────┐
          │ Check Custom Config  │
          │ (tenant overrides)   │
          └──────────┬───────────┘
                     │
                     ▼
          ┌──────────────────────┐
          │  Return Allowed List │
          └──────────────────────┘
```

## Policy Evaluation Timeline

```
Time (μs)    Event
─────────────────────────────────────────────────────
   0         Request arrives
  10         Middleware: Extract tenant_id
  20         OPA: Create PolicyInput
  30         OPA: Load policies from cache
  50         OPA: Evaluate tenant/route/allow
  80         OPA: Match policy rules
 100         OPA: Return decision
 110         Middleware: Check result.Allowed
 120         Cache result in Gin context
 130         Continue to next middleware

Total: ~100μs per policy check
```

## Error Handling Flow

```
┌─────────────────────────────────────────────────────┐
│              Policy Evaluation Error                 │
└───────────────────┬─────────────────────────────────┘
                    │
        ┌───────────┼───────────┐
        │           │           │
        ▼           ▼           ▼
   ┌────────┐  ┌────────┐  ┌────────┐
   │Timeout │  │Policy  │  │Tenant  │
   │        │  │Error   │  │Missing │
   └────┬───┘  └────┬───┘  └────┬───┘
        │           │           │
        └───────────┼───────────┘
                    │
                    ▼
        ┌───────────────────────┐
        │  Log Error with       │
        │  - tenant_id          │
        │  - path               │
        │  - error message      │
        │  - duration           │
        └───────────┬───────────┘
                    │
                    ▼
        ┌───────────────────────┐
        │  Return 500 or 403    │
        │  {                    │
        │    error: "..."       │
        │    reason: "..."      │
        │  }                    │
        └───────────────────────┘
```

## Data Flow: Extension Check

```
Handler Code
     │
     ▼
opaMiddleware.CheckExtensionInContext(c, "circuit_breaker")
     │
     ├─► Check cached result in context ─► Return if exists
     │
     ├─► No cache, create PolicyInput:
     │   {
     │     tenant_id: "tenant-123",
     │     resource: "circuit_breaker",
     │     action: "use_extension"
     │   }
     │
     ├─► Call OPA: tenant/extension/allow
     │   │
     │   ├─► Load tenant tier ─► "pro"
     │   │
     │   ├─► Get tier extensions ─► ["...", "cache", "loadbal"]
     │   │
     │   ├─► Check custom config ─► None
     │   │
     │   ├─► Match resource ─► "circuit_breaker" NOT in list
     │   │
     │   └─► Return: { allowed: false }
     │
     ├─► Cache result in context
     │
     └─► Return: false

Handler proceeds without circuit breaker
```

## Monitoring Dashboard Layout

```
┌────────────────────────────────────────────────────────┐
│               OPA Policy Metrics                        │
├────────────────────────────────────────────────────────┤
│                                                         │
│  Policy Evaluations/sec:  1,234                        │
│  Avg Latency:            95μs                          │
│  P95 Latency:            150μs                         │
│  P99 Latency:            280μs                         │
│                                                         │
├────────────────────────────────────────────────────────┤
│              Decision Breakdown                         │
├────────────────────────────────────────────────────────┤
│                                                         │
│  Allowed:    ████████████████░░░░  85%                │
│  Denied:     ███░░░░░░░░░░░░░░░░░  15%                │
│                                                         │
├────────────────────────────────────────────────────────┤
│         Top Denied Reasons                              │
├────────────────────────────────────────────────────────┤
│                                                         │
│  1. Route not in tier access      45%                  │
│  2. Extension not available       30%                  │
│  3. Tenant tier insufficient      15%                  │
│  4. Path explicitly blocked       10%                  │
│                                                         │
└────────────────────────────────────────────────────────┘
```

---

**Diagram Version**: 1.0  
**Last Updated**: 2025-11-02  
**Purpose**: Visual reference for OPA integration architecture

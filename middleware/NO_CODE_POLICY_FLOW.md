# No-Code Policy Management Flow

## 1. High-Level Architecture

```mermaid
graph TB
    subgraph "Frontend Layer"
        UI[React Admin Panel]
        PB[Policy Builder Form]
        PL[Policy List View]
        PD[Policy Details]
    end

    subgraph "API Gateway Layer"
        AUTH[JWT Auth Middleware]
        RBAC[RBAC Middleware]
        AUDIT[Audit Log Middleware]
        API[Admin API Routes]
    end

    subgraph "Business Logic Layer"
        RGEN[Rego Generator]
        PSERV[Policy Version Service]
        APPR[Approval Handler]
        SHAD[Shadow Evaluator]
    end

    subgraph "Data Layer"
        DB[(PostgreSQL)]
        REDIS[(Redis Cache)]
        FILES[Policy Files .rego]
    end

    subgraph "Runtime Layer"
        OPA[OPA Engine]
        PROXY[Request Proxy]
        EVAL[Policy Evaluator]
    end

    UI --> PB
    UI --> PL
    UI --> PD
    
    PB --> API
    PL --> API
    PD --> API
    
    API --> AUTH
    AUTH --> RBAC
    RBAC --> AUDIT
    AUDIT --> RGEN
    AUDIT --> PSERV
    AUDIT --> APPR
    
    RGEN --> PSERV
    PSERV --> DB
    PSERV --> FILES
    APPR --> DB
    SHAD --> OPA
    
    PSERV --> OPA
    FILES --> OPA
    
    PROXY --> EVAL
    EVAL --> OPA
    OPA --> REDIS
    
    AUDIT --> DB

    style UI fill:#e1f5ff
    style OPA fill:#fff4e1
    style DB fill:#f0e1ff
    style RGEN fill:#e1ffe1
```

## 2. Policy Creation Flow

```mermaid
sequenceDiagram
    actor PM as Policy Manager
    participant UI as React Admin UI
    participant API as Admin API
    participant RGEN as Rego Generator
    participant PSERV as Policy Service
    participant DB as PostgreSQL
    
    PM->>UI: Fill No-Code Form
    Note over PM,UI: Select type, tier, extensions, etc.
    
    UI->>UI: Live Preview Rego
    Note over UI: generateRegoFromBuilder()
    
    PM->>UI: Click "Create Policy"
    
    UI->>API: POST /admin/policies
    Note over UI,API: {name, type, formData}
    
    API->>API: Validate JWT Token
    API->>API: Check RBAC (policy_manager)
    
    API->>RGEN: Generate Rego from Form
    Note over RGEN: generateExtensionPolicy()<br/>generateRoutePolicy()<br/>generateBreakingChangePolicy()
    
    RGEN-->>API: Generated Rego Content
    
    API->>PSERV: CreatePolicyVersion()
    Note over PSERV: name, version, rego_content,<br/>author, changelog
    
    PSERV->>DB: INSERT policy_versions
    Note over DB: status=DRAFT<br/>is_active=false<br/>rollout_percentage=0
    
    DB-->>PSERV: Policy ID
    PSERV-->>API: Policy Created
    
    API->>DB: INSERT audit_log
    Note over DB: action=CREATE_POLICY<br/>user_id, timestamp
    
    API-->>UI: 201 Created {policy}
    UI-->>PM: Success Message + Policy Preview
```

## 3. Approval Workflow

```mermaid
sequenceDiagram
    actor PM as Policy Manager
    actor ADMIN as Admin
    participant UI as React UI
    participant API as Admin API
    participant APPR as Approval Handler
    participant DB as PostgreSQL
    participant NOTIF as Notification Service
    
    Note over PM,DB: Step 1: Submit for Approval
    
    PM->>UI: Click "Submit for Approval"
    UI->>API: POST /admin/policies/:id/submit
    
    API->>APPR: SubmitPolicyForApproval(id)
    APPR->>DB: SELECT policy WHERE id=?
    DB-->>APPR: Policy (status=DRAFT)
    
    APPR->>APPR: Validate can submit
    Note over APPR: Check status==DRAFT
    
    APPR->>DB: UPDATE policy_versions<br/>SET approval_status='PENDING'
    DB-->>APPR: Updated
    
    APPR->>NOTIF: Notify Admins
    Note over NOTIF: Email/Slack notification
    
    APPR-->>API: Submitted
    API->>DB: INSERT audit_log
    API-->>UI: 200 OK
    UI-->>PM: "Policy submitted for review"
    
    Note over PM,DB: Step 2: Admin Review
    
    ADMIN->>UI: View Pending Policies
    UI->>API: GET /admin/policies?status=pending
    API-->>UI: List of pending policies
    
    ADMIN->>UI: Review Policy Details
    UI->>API: GET /admin/policies/:id
    API-->>UI: Policy + Generated Rego
    
    alt Approve
        ADMIN->>UI: Click "Approve"
        UI->>API: POST /admin/policies/:id/approve
        
        API->>APPR: ApprovePolicy(id)
        APPR->>DB: UPDATE policy_versions<br/>SET approval_status='APPROVED'<br/>approved_by=admin_id<br/>approved_at=NOW()<br/>rollout_percentage=0
        
        DB-->>APPR: Updated
        APPR->>NOTIF: Notify Policy Manager
        APPR-->>API: Approved
        
        API->>DB: INSERT audit_log
        API-->>UI: 200 OK
        UI-->>ADMIN: "Policy approved"
        
    else Reject
        ADMIN->>UI: Click "Reject" + Reason
        UI->>API: POST /admin/policies/:id/reject<br/>{reason: "..."}
        
        API->>APPR: RejectPolicy(id, reason)
        APPR->>DB: UPDATE policy_versions<br/>SET approval_status='REJECTED'<br/>rejected_by=admin_id<br/>rejected_at=NOW()<br/>rejection_reason=reason
        
        DB-->>APPR: Updated
        APPR->>NOTIF: Notify Policy Manager
        APPR-->>API: Rejected
        
        API->>DB: INSERT audit_log
        API-->>UI: 200 OK
        UI-->>ADMIN: "Policy rejected"
    end
```

## 4. Staged Rollout & Activation

```mermaid
sequenceDiagram
    actor ADMIN as Admin
    participant UI as React UI
    participant API as Admin API
    participant PSERV as Policy Service
    participant DB as PostgreSQL
    participant OPA as OPA Engine
    participant FS as File System
    participant SHAD as Shadow Evaluator
    
    Note over ADMIN,SHAD: Stage 1: Shadow Mode (Optional)
    
    ADMIN->>UI: Enable Shadow Mode
    UI->>API: POST /admin/policies/:id/shadow<br/>{enable: true}
    
    API->>PSERV: EnableShadowMode(id)
    PSERV->>DB: UPDATE policy_versions<br/>SET is_shadow=true
    
    DB-->>PSERV: Updated
    PSERV->>OPA: Load Shadow Policy
    PSERV-->>API: Shadow enabled
    
    API-->>UI: 200 OK
    UI-->>ADMIN: "Shadow mode active"
    
    Note over ADMIN,SHAD: Requests evaluated in parallel
    
    loop Monitor Shadow Results
        SHAD->>SHAD: Evaluate with shadow policy
        SHAD->>DB: Record divergence
        ADMIN->>UI: Check Divergence Stats
        UI->>API: GET /admin/policies/:id/divergence
        API->>SHAD: GetDivergenceStats(id)
        SHAD->>DB: SELECT divergence metrics
        DB-->>SHAD: Stats
        SHAD-->>API: {divergence_rate, sample_diffs}
        API-->>UI: Divergence Data
        UI-->>ADMIN: Display Charts
    end
    
    Note over ADMIN,SHAD: Stage 2: Gradual Rollout
    
    ADMIN->>UI: Set Rollout 10%
    UI->>API: PATCH /admin/policies/:id/rollout<br/>{percentage: 10}
    
    API->>APPR: UpdateRolloutPercentage(id, 10)
    APPR->>DB: UPDATE policy_versions<br/>SET rollout_percentage=10
    
    DB-->>APPR: Updated
    APPR-->>API: Rollout updated
    API->>DB: INSERT audit_log
    API-->>UI: 200 OK
    UI-->>ADMIN: "10% rollout active"
    
    Note over ADMIN: Monitor metrics, errors
    
    ADMIN->>UI: Increase to 50%
    UI->>API: PATCH /admin/policies/:id/rollout<br/>{percentage: 50}
    API->>APPR: UpdateRolloutPercentage(id, 50)
    APPR->>DB: UPDATE rollout_percentage=50
    API-->>UI: 200 OK
    
    Note over ADMIN: Continue monitoring
    
    ADMIN->>UI: Full Rollout 100%
    UI->>API: PATCH /admin/policies/:id/rollout<br/>{percentage: 100}
    API->>APPR: UpdateRolloutPercentage(id, 100)
    APPR->>DB: UPDATE rollout_percentage=100
    API-->>UI: 200 OK
    
    Note over ADMIN,FS: Stage 3: Activation
    
    ADMIN->>UI: Click "Activate Policy"
    UI->>API: POST /admin/policies/:id/activate
    
    API->>PSERV: ActivatePolicy(id)
    
    PSERV->>DB: SELECT policy WHERE id=?
    DB-->>PSERV: Policy (status=APPROVED, rollout=100%)
    
    PSERV->>PSERV: Validate can activate
    Note over PSERV: Check approval_status==APPROVED<br/>AND rollout_percentage==100
    
    PSERV->>DB: SELECT active policy (same name)
    DB-->>PSERV: Previous version (if exists)
    
    alt Previous version exists
        PSERV->>DB: UPDATE old version<br/>SET is_active=false
    end
    
    PSERV->>DB: UPDATE new version<br/>SET is_active=true<br/>activated_at=NOW()
    
    PSERV->>FS: Write .rego file
    Note over FS: ./policies/policy-name-v1.0.0.rego
    
    PSERV->>OPA: Hot Reload Policies
    Note over OPA: POST /v1/policies
    
    OPA-->>PSERV: Policies Reloaded
    PSERV-->>API: Activated
    
    API->>DB: INSERT audit_log
    API-->>UI: 200 OK {previous_version}
    UI-->>ADMIN: "Policy activated successfully"
```

## 5. Runtime Policy Enforcement

```mermaid
sequenceDiagram
    actor CLIENT as Client/Tenant
    participant PROXY as Middleware Proxy
    participant CTX as Context Extractor
    participant EVAL as Policy Evaluator
    participant OPA as OPA Engine
    participant CACHE as Redis Cache
    participant DB as PostgreSQL
    participant BACKEND as Backend Service
    
    CLIENT->>PROXY: HTTP Request
    Note over CLIENT,PROXY: GET /api/users<br/>Headers: X-Tenant-ID: tenant-123
    
    PROXY->>CTX: Extract Context
    CTX->>CTX: Parse Headers
    Note over CTX: tenant_id, resource,<br/>path, method, user
    
    CTX-->>PROXY: Request Context
    
    PROXY->>EVAL: Evaluate Policies
    
    EVAL->>CACHE: Check cached decision
    Note over CACHE: key=tenant:tenant-123:resource:users
    
    alt Cache Hit
        CACHE-->>EVAL: Cached Result
    else Cache Miss
        EVAL->>OPA: Evaluate Policy
        Note over OPA: Input: {<br/>  tenant_id: "tenant-123",<br/>  resource: "users",<br/>  path: "/api/users",<br/>  method: "GET"<br/>}
        
        OPA->>OPA: Load Active Policies
        Note over OPA: tenant_extension.rego<br/>tenant_route.rego<br/>breaking_change.rego
        
        OPA->>OPA: Execute Rego Rules
        Note over OPA: allow if {<br/>  input.resource in<br/>  allowed_extensions(...)<br/>}
        
        OPA-->>EVAL: Decision Result
        Note over OPA: {<br/>  allow: true,<br/>  reason: "...",<br/>  matched_policies: [...]<br/>}
        
        EVAL->>CACHE: Store Decision
        Note over CACHE: TTL=300s
    end
    
    alt Policy ALLOW
        EVAL-->>PROXY: Allowed
        PROXY->>BACKEND: Forward Request
        BACKEND-->>PROXY: Response
        PROXY-->>CLIENT: 200 OK + Response
        
    else Policy DENY
        EVAL-->>PROXY: Denied
        
        PROXY->>DB: Log Policy Violation
        Note over DB: INSERT policy_violations<br/>tenant_id, path, reason
        
        PROXY-->>CLIENT: 403 Forbidden
        Note over CLIENT: {<br/>  error: "Access denied",<br/>  reason: "Tier limit exceeded"<br/>}
    end
    
    PROXY->>DB: Record Metrics
    Note over DB: UPDATE policy_versions<br/>SET evaluation_count++
```

## 6. Monitoring & Audit Dashboard

```mermaid
sequenceDiagram
    actor ADMIN as Admin
    participant UI as Dashboard UI
    participant API as Admin API
    participant DB as PostgreSQL
    participant METRICS as Metrics Service
    
    ADMIN->>UI: Open Dashboard
    
    par Policy Stats
        UI->>API: GET /admin/policies/stats
        API->>DB: SELECT policy metrics
        DB-->>API: {total, active, pending, approved}
        API-->>UI: Policy Stats
    and Violation Trends
        UI->>API: GET /admin/violations/trends
        API->>DB: SELECT violations<br/>GROUP BY date, tenant
        DB-->>API: Violation data
        API-->>UI: Chart Data
    and Audit Trail
        UI->>API: GET /admin/audit-logs
        API->>DB: SELECT audit_logs<br/>ORDER BY timestamp DESC
        DB-->>API: Recent actions
        API-->>UI: Audit Log Entries
    and Rollout Status
        UI->>API: GET /admin/policies/rollout-status
        API->>DB: SELECT policies<br/>WHERE rollout_percentage < 100
        DB-->>API: In-progress rollouts
        API-->>UI: Rollout Progress
    end
    
    UI-->>ADMIN: Display Dashboard
    
    Note over ADMIN,METRICS: Real-time Updates
    
    loop Every 30 seconds
        UI->>API: GET /admin/metrics/live
        API->>METRICS: Get Current Metrics
        METRICS->>DB: Latest data
        DB-->>METRICS: Metrics
        METRICS-->>API: Live stats
        API-->>UI: Update charts
        UI-->>ADMIN: Refresh display
    end
    
    Note over ADMIN,METRICS: Drill-Down Analysis
    
    ADMIN->>UI: Click on Policy
    UI->>API: GET /admin/policies/:id/analytics
    
    API->>DB: SELECT detailed metrics
    Note over DB: Evaluation count,<br/>Allow/Deny ratio,<br/>Top violating tenants
    
    DB-->>API: Analytics data
    API-->>UI: Detailed view
    UI-->>ADMIN: Show charts & tables
```

## 7. Policy Comparison & Version Control

```mermaid
sequenceDiagram
    actor PM as Policy Manager
    participant UI as React UI
    participant API as Admin API
    participant PSERV as Policy Service
    participant DB as PostgreSQL
    
    PM->>UI: View Policy History
    UI->>API: GET /admin/policies?name=tenant-extension
    API->>DB: SELECT * FROM policy_versions<br/>WHERE name='tenant-extension'<br/>ORDER BY created_at DESC
    
    DB-->>API: All versions
    API-->>UI: Version List
    UI-->>PM: Display version timeline
    
    Note over PM: v1.0.0, v1.1.0, v2.0.0, etc.
    
    PM->>UI: Compare v1.0.0 vs v2.0.0
    UI->>API: GET /admin/policies/compare/v1.0.0/v2.0.0
    
    API->>PSERV: ComparePolicyVersions(v1, v2)
    
    PSERV->>DB: SELECT * WHERE version='v1.0.0'
    DB-->>PSERV: Policy v1
    
    PSERV->>DB: SELECT * WHERE version='v2.0.0'
    DB-->>PSERV: Policy v2
    
    PSERV->>PSERV: Generate Diff
    Note over PSERV: Compare rego_content,<br/>approval status,<br/>performance metrics
    
    PSERV-->>API: Comparison Result
    Note over API: {<br/>  changes: [...]<br/>  added_lines: [...],<br/>  removed_lines: [...],<br/>  metrics_diff: {...}<br/>}
    
    API-->>UI: Diff Data
    UI-->>PM: Display side-by-side comparison
    Note over UI: Syntax highlighting,<br/>Change indicators,<br/>Metric comparisons
```

## 8. Data Flow Architecture

```mermaid
flowchart TD
    subgraph "User Interface"
        A[Policy Builder Form]
        B[Policy List]
        C[Approval Queue]
        D[Dashboard]
    end
    
    subgraph "API Layer"
        E[JWT Auth]
        F[RBAC Check]
        G[Route Handlers]
    end
    
    subgraph "Business Logic"
        H[Rego Generator]
        I[Policy Version Service]
        J[Approval Handler]
        K[Shadow Evaluator]
    end
    
    subgraph "Storage"
        L[(PostgreSQL)]
        M[(Redis Cache)]
        N[File System .rego]
    end
    
    subgraph "Runtime"
        O[OPA Engine]
        P[Policy Evaluator]
        Q[Request Interceptor]
    end
    
    A -->|Form Data| E
    B -->|List Request| E
    C -->|Approval Action| E
    D -->|Metrics Request| E
    
    E --> F
    F --> G
    
    G --> H
    G --> I
    G --> J
    G --> K
    
    H -->|Generated Rego| I
    I --> L
    I --> N
    J --> L
    K --> O
    
    N --> O
    M --> P
    O --> P
    
    Q --> P
    P --> L
    
    style A fill:#e1f5ff
    style O fill:#fff4e1
    style L fill:#f0e1ff
    style H fill:#e1ffe1
```

## Key Features Summary

### ✨ No Code Experience
- Visual form builder for all policy types
- Dynamic fields based on policy type
- Live Rego preview (read-only)
- Template-based generation

### 🔒 Security & Governance
- Mandatory approval workflow
- Role-based access control (RBAC)
- Complete audit trail
- JWT authentication
- IP tracking and user agent logging

### 🚀 Safe Deployment
- Shadow mode testing (parallel evaluation)
- Staged rollout (0% → 10% → 50% → 100%)
- Easy rollback capability
- No downtime deployments
- Hot reload OPA engine

### 📊 Monitoring & Analytics
- Policy evaluation metrics
- Divergence tracking
- Violation logging and trends
- Real-time dashboard
- Version comparison tools

### 🎯 Developer Friendly
- Intuitive React UI (Ant Design)
- Real-time validation
- Policy comparison tools
- Version history
- Comprehensive documentation

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        DEVELOPER ADMIN (User)                                │
│                    Access via React Admin Panel UI                           │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                       STEP 1: POLICY CREATION                                │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  No-Code Form Builder (React Component)                            │     │
│  │  ┌──────────────────────────────────────────────────────────┐     │     │
│  │  │  Select Policy Type:                                      │     │     │
│  │  │  ○ Tenant Extension (feature access by tier)             │     │     │
│  │  │  ○ Route Access (path-based permissions)                 │     │     │
│  │  │  ○ Breaking Change Rules (API versioning safety)         │     │     │
│  │  └──────────────────────────────────────────────────────────┘     │     │
│  │                                                                     │     │
│  │  Dynamic Form Fields (based on selected type):                     │     │
│  │  ┌──────────────────────────────────────────────────────────┐     │     │
│  │  │ IF Tenant Extension:                                      │     │     │
│  │  │   - Tenant Tier (Free/Basic/Pro/Enterprise)              │     │     │
│  │  │   - Allowed Extensions (checkboxes)                      │     │     │
│  │  │     ☐ Circuit Breaker  ☐ Rate Limiting                   │     │     │
│  │  │     ☐ Load Balancing   ☐ Caching                         │     │     │
│  │  │     ☐ Authentication   ☐ CORS                            │     │     │
│  │  │                                                           │     │     │
│  │  │ IF Route Access:                                         │     │     │
│  │  │   - Category (Public/Authenticated/Premium/Admin)        │     │     │
│  │  │   - Path Pattern (/api/users/*, /admin/*)                │     │     │
│  │  │                                                           │     │     │
│  │  │ IF Breaking Change:                                      │     │     │
│  │  │   - Rule Type (Endpoint/Field/Type/Auth changes)         │     │     │
│  │  │   - Severity (Critical/High/Medium/Low)                  │     │     │
│  │  └──────────────────────────────────────────────────────────┘     │     │
│  │                                                                     │     │
│  │  Common Fields:                                                    │     │
│  │  - Policy Name                                                     │     │
│  │  - Description                                                     │     │
│  │  - Version (auto-generated: v1.0.0)                               │     │
│  │                                                                     │     │
│  │  [Preview Generated Rego] ← Live preview of policy code          │     │
│  │  [Create Policy]                                                   │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │ POST /admin/policies
                               │ {form data} → Rego generator
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                    STEP 2: BACKEND PROCESSING                                │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Rego Generator Service (TypeScript/Go)                           │     │
│  │                                                                     │     │
│  │  generateExtensionPolicy(formData) → .rego file                   │     │
│  │  generateRoutePolicy(formData) → .rego file                       │     │
│  │  generateBreakingChangePolicy(formData) → .rego file              │     │
│  │                                                                     │     │
│  │  Templates:                                                        │     │
│  │  ┌─────────────────────────────────────────────────────┐          │     │
│  │  │ package tenant.extension                             │          │     │
│  │  │ import future.keywords.if                            │          │     │
│  │  │                                                      │          │     │
│  │  │ custom_tenant_config := {                           │          │     │
│  │  │   "tenant-id": {                                    │          │     │
│  │  │     "tier": "{{TIER}}",                            │          │     │
│  │  │     "custom_extensions": {{EXTENSIONS_ARRAY}}      │          │     │
│  │  │   }                                                 │          │     │
│  │  │ }                                                   │          │     │
│  │  │                                                      │          │     │
│  │  │ allow if {                                          │          │     │
│  │  │   input.tenant_id                                   │          │     │
│  │  │   input.resource in allowed_extensions(...)         │          │     │
│  │  │ }                                                   │          │     │
│  │  └─────────────────────────────────────────────────────┘          │     │
│  └────────────────────────────────────────────────────────────────────┘     │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Policy Version Service                                            │     │
│  │  - Save to database (policy_versions table)                        │     │
│  │  - Status: DRAFT                                                   │     │
│  │  - Store: name, version, rego_content, author, changelog          │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                    STEP 3: APPROVAL WORKFLOW                                 │
│                                                                              │
│  Policy Manager → Submit for Approval                                       │
│  POST /admin/policies/:id/submit                                            │
│  Status: DRAFT → PENDING                                                    │
│                               │                                              │
│                               ▼                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Admin Review                                                      │     │
│  │  - View policy details                                            │     │
│  │  - See generated Rego code                                        │     │
│  │  - Test in sandbox (optional)                                     │     │
│  │                                                                     │     │
│  │  Decision:                                                         │     │
│  │  [Approve] → POST /admin/policies/:id/approve                     │     │
│  │              Status: PENDING → APPROVED                           │     │
│  │              rollout_percentage = 0%                              │     │
│  │                                                                     │     │
│  │  [Reject]  → POST /admin/policies/:id/reject                      │     │
│  │              Status: PENDING → REJECTED                           │     │
│  │              reason: "Explanation..."                             │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                  STEP 4: STAGED ROLLOUT                                      │
│                                                                              │
│  Canary Deployment Pattern:                                                 │
│                                                                              │
│  Stage 1: Shadow Mode (Optional Testing)                                    │
│  POST /admin/policies/:id/shadow { "enable": true }                         │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  - Policy runs in parallel with active policy                      │     │
│  │  - Evaluates requests but doesn't enforce                          │     │
│  │  - Collects divergence metrics                                     │     │
│  │  - GET /admin/policies/:id/divergence → Stats                      │     │
│  └────────────────────────────────────────────────────────────────────┘     │
│                               │                                              │
│                               ▼                                              │
│  Stage 2: Gradual Rollout                                                   │
│  PATCH /admin/policies/:id/rollout { "percentage": X }                      │
│                                                                              │
│  0% ────→ 10% ────→ 50% ────→ 100%                                          │
│  (approved) (monitor) (monitor) (full)                                      │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Rollout Progression (Admin controlled):                          │     │
│  │                                                                     │     │
│  │  0%: Approved but inactive                                        │     │
│  │      - Can be activated for shadow testing                        │     │
│  │                                                                     │     │
│  │  10%: Initial production test                                     │     │
│  │      - 10% of requests use new policy                             │     │
│  │      - 90% use previous policy                                    │     │
│  │      - Monitor metrics, errors                                    │     │
│  │                                                                     │     │
│  │  50%: Half deployment                                             │     │
│  │      - 50% traffic on new policy                                  │     │
│  │      - Confidence building                                        │     │
│  │                                                                     │     │
│  │  100%: Full deployment                                            │     │
│  │      - All traffic uses new policy                                │     │
│  │      - Previous version can be kept for rollback                  │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                     STEP 5: ACTIVATION                                       │
│                                                                              │
│  POST /admin/policies/:id/activate (Admin only)                             │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Pre-activation Checks:                                            │     │
│  │  ✓ Status = APPROVED                                              │     │
│  │  ✓ Rollout = 100%                                                 │     │
│  │  ✓ No conflicts with other policies                               │     │
│  │                                                                     │     │
│  │  Actions:                                                          │     │
│  │  1. Mark policy as active (is_active = true)                      │     │
│  │  2. Deactivate previous version (if exists)                       │     │
│  │  3. Write .rego file to ./policies directory                      │     │
│  │  4. Hot reload OPA engine                                         │     │
│  │     POST /admin/policies/reload                                   │     │
│  │                                                                     │     │
│  │  Result:                                                           │     │
│  │  - Policy now enforced on all matching requests                   │     │
│  │  - OPA evaluates based on generated Rego                          │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                  STEP 6: RUNTIME ENFORCEMENT                                 │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Request Flow:                                                     │     │
│  │                                                                     │     │
│  │  Client Request → Middleware Gateway                              │     │
│  │         │                                                          │     │
│  │         ▼                                                          │     │
│  │  Extract Context: tenant_id, resource, path, method               │     │
│  │         │                                                          │     │
│  │         ▼                                                          │     │
│  │  OPA Policy Evaluation (using generated .rego files)              │     │
│  │  ┌──────────────────────────────────────────────────┐             │     │
│  │  │ package tenant.extension                          │             │     │
│  │  │                                                   │             │     │
│  │  │ input := {                                       │             │     │
│  │  │   "tenant_id": "tenant-123",                    │             │     │
│  │  │   "resource": "circuit_breaker"                 │             │     │
│  │  │ }                                                │             │     │
│  │  │                                                   │             │     │
│  │  │ allow if {                                       │             │     │
│  │  │   "circuit_breaker" in allowed_extensions(...)   │             │     │
│  │  │ }                                                │             │     │
│  │  │                                                   │             │     │
│  │  │ → Result: { "allow": true }                     │             │     │
│  │  └──────────────────────────────────────────────────┘             │     │
│  │         │                                                          │     │
│  │         ▼                                                          │     │
│  │  Decision:                                                         │     │
│  │  ✓ ALLOW  → Forward request to backend                           │     │
│  │  ✗ DENY   → Return 403 Forbidden                                 │     │
│  │             Log policy violation                                  │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                   STEP 7: MONITORING & AUDIT                                 │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Audit Logs (audit_logs table)                                    │     │
│  │  - Track all admin actions                                        │     │
│  │  - WHO: user_id, email, role                                      │     │
│  │  - WHAT: action (create/approve/activate)                         │     │
│  │  - WHEN: timestamp                                                │     │
│  │  - DETAILS: request/response body                                 │     │
│  └────────────────────────────────────────────────────────────────────┘     │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Policy Violations (policy_violations table)                      │     │
│  │  - tenant_id, violation_type                                      │     │
│  │  - request_path, method                                           │     │
│  │  - policy_result (deny reason)                                    │     │
│  │  - timestamp                                                       │     │
│  └────────────────────────────────────────────────────────────────────┘     │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐     │
│  │  Metrics Dashboard (React UI)                                     │     │
│  │  - Policy evaluation count                                        │     │
│  │  - Approval/rejection rates                                       │     │
│  │  - Shadow mode divergence stats                                   │     │
│  │  - Rollout progression timeline                                   │     │
│  │  - Violation trends by tenant                                     │     │
│  └────────────────────────────────────────────────────────────────────┘     │
└─────────────────────────────────────────────────────────────────────────────┘


## USER PERSONAS & PERMISSIONS

┌──────────────────────────────────────────────────────────────┐
│  ROLE: Policy Manager                                        │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Permissions:                                           │  │
│  │ ✓ Create policies via no-code builder                 │  │
│  │ ✓ Edit draft policies                                 │  │
│  │ ✓ Submit for approval                                 │  │
│  │ ✓ View all policies                                   │  │
│  │ ✗ Approve policies                                    │  │
│  │ ✗ Activate/Deactivate                                 │  │
│  │ ✗ Change rollout percentage                           │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────────┐
│  ROLE: Admin                                                  │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ All Policy Manager permissions PLUS:                   │  │
│  │ ✓ Approve/Reject policies                             │  │
│  │ ✓ Activate/Deactivate policies                        │  │
│  │ ✓ Control rollout percentage                          │  │
│  │ ✓ Enable shadow mode                                  │  │
│  │ ✓ Hot reload OPA engine                               │  │
│  │ ✓ View audit logs                                     │  │
│  │ ✓ Compare policy versions                             │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘


## DATABASE SCHEMA

┌────────────────────────────────────────────────────────────────┐
│  policy_versions                                                │
├────────────────────────────────────────────────────────────────┤
│  id                  UUID PRIMARY KEY                           │
│  name                VARCHAR                                    │
│  version             VARCHAR                                    │
│  rego_content        TEXT (generated from no-code form)         │
│  author              VARCHAR                                    │
│  changelog           TEXT                                       │
│  approval_status     ENUM (draft, pending, approved, rejected)  │
│  approved_by         VARCHAR                                    │
│  approved_at         TIMESTAMP                                  │
│  rejected_by         VARCHAR                                    │
│  rejected_at         TIMESTAMP                                  │
│  rejection_reason    TEXT                                       │
│  is_active           BOOLEAN                                    │
│  is_shadow           BOOLEAN                                    │
│  rollout_percentage  INTEGER (0-100)                            │
│  evaluation_count    INTEGER                                    │
│  decision_divergence INTEGER                                    │
│  created_at          TIMESTAMP                                  │
│  activated_at        TIMESTAMP                                  │
│  updated_at          TIMESTAMP                                  │
└────────────────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────────────────┐
│  audit_logs                                                     │
├────────────────────────────────────────────────────────────────┤
│  id                  UUID PRIMARY KEY                           │
│  user_id             VARCHAR                                    │
│  user_email          VARCHAR                                    │
│  user_role           VARCHAR                                    │
│  action              VARCHAR (create, approve, activate, etc.)  │
│  resource_type       VARCHAR (policy)                           │
│  resource_id         VARCHAR                                    │
│  request_method      VARCHAR                                    │
│  request_path        VARCHAR                                    │
│  request_body        JSONB                                      │
│  response_status     INTEGER                                    │
│  response_body       JSONB                                      │
│  ip_address          VARCHAR                                    │
│  user_agent          VARCHAR                                    │
│  timestamp           TIMESTAMP                                  │
└────────────────────────────────────────────────────────────────┘


## KEY FEATURES

✨ NO CODE REQUIRED
   - Visual form builder for all policy types
   - Live Rego preview (read-only for developers)
   - Template-based generation

🔒 SECURITY & COMPLIANCE
   - Mandatory approval workflow
   - Role-based access control (RBAC)
   - Complete audit trail
   - JWT authentication

🚀 SAFE DEPLOYMENT
   - Shadow mode testing
   - Staged rollout (0% → 10% → 50% → 100%)
   - Easy rollback capability
   - No downtime deployments

📊 MONITORING
   - Policy evaluation metrics
   - Divergence tracking
   - Violation logging
   - Admin dashboard

🎯 DEVELOPER FRIENDLY
   - Intuitive React UI (Ant Design)
   - Real-time validation
   - Policy comparison tools
   - Version history

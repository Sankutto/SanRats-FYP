# Policy vs Customization Architecture - Visual Guide

## 1. Conceptual Layer Separation

```mermaid
graph TB
    subgraph "APPLICATION LAYERS"
        Request[Incoming Request<br/>GET /api/v1/analytics/reports<br/>X-Tenant-ID: rootcode<br/>X-Customization-ID: analytics-v2]
        
        subgraph "FEATURE LAYER - Customizations"
            CustValidation[Customization Validation]
            CustCheck{Does tenant have<br/>this customization?}
            RouteCheck{Is route part of<br/>this customization?}
            CustResult[✅ Route Available]
        end
        
        subgraph "SECURITY LAYER - Policies"
            PolicyResolution[Policy Resolution]
            PolicyCheck{Which policies<br/>apply to endpoint?}
            BindingCheck{Does tenant have<br/>required policies?}
            OPAEval[OPA Policy Evaluation]
            PolicyResult[✅/❌ Allow/Deny]
        end
        
        subgraph "ROUTING LAYER"
            Proxy[Proxy to Backend]
            Backend[Backend Service]
        end
    end
    
    Request --> CustValidation
    CustValidation --> CustCheck
    CustCheck -->|YES| RouteCheck
    CustCheck -->|NO| Reject1[❌ 403: Invalid Customization]
    RouteCheck -->|YES| CustResult
    RouteCheck -->|NO| Reject2[❌ 403: Route Not in Customization]
    
    CustResult --> PolicyResolution
    PolicyResolution --> PolicyCheck
    PolicyCheck --> BindingCheck
    BindingCheck -->|YES| OPAEval
    BindingCheck -->|NO| Reject3[❌ 403: Missing Policy]
    OPAEval -->|ALLOW| PolicyResult
    OPAEval -->|DENY| Reject4[❌ 403: Policy Denied]
    
    PolicyResult --> Proxy
    Proxy --> Backend
    Backend --> Response[✅ 200 OK: Response]
    
    style CustValidation fill:#e1f5ff
    style PolicyResolution fill:#fff4e1
    style CustResult fill:#d4edda
    style PolicyResult fill:#d4edda
    style Reject1 fill:#f8d7da
    style Reject2 fill:#f8d7da
    style Reject3 fill:#f8d7da
    style Reject4 fill:#f8d7da
```

## 2. Complete Request Flow - Sequence Diagram

```mermaid
sequenceDiagram
    participant Client
    participant Middleware
    participant CustomizationValidator
    participant CustomizationDB
    participant PolicyResolver
    participant EndpointPolicyRegistry
    participant PolicyDB
    participant OPA
    participant Backend
    
    Client->>Middleware: GET /api/v1/analytics/reports<br/>X-Tenant-ID: rootcode<br/>X-Customization-ID: analytics-v2
    
    rect rgb(225, 245, 255)
        Note over Middleware,CustomizationDB: FEATURE LAYER: Customization Validation
        Middleware->>CustomizationValidator: Validate customization
        CustomizationValidator->>CustomizationDB: SELECT * FROM tenant_customizations<br/>WHERE tenant_id='rootcode'<br/>AND customization_id='analytics-v2'
        CustomizationDB-->>CustomizationValidator: ✅ Found active subscription
        
        CustomizationValidator->>CustomizationDB: SELECT * FROM customization_routes<br/>WHERE customization_id='analytics-v2'<br/>AND route_path='/api/v1/analytics/reports'
        CustomizationDB-->>CustomizationValidator: ✅ Route exists in customization
        CustomizationValidator-->>Middleware: ✅ Customization validated
    end
    
    rect rgb(255, 244, 225)
        Note over Middleware,OPA: SECURITY LAYER: Policy Enforcement
        Middleware->>PolicyResolver: Resolve policies for request
        
        PolicyResolver->>EndpointPolicyRegistry: Get required policies<br/>for endpoint + customization
        EndpointPolicyRegistry->>PolicyDB: SELECT * FROM endpoint_policy_mappings<br/>WHERE endpoint_pattern='/api/v1/analytics/reports'<br/>AND customization_id='analytics-v2'
        PolicyDB-->>EndpointPolicyRegistry: Found: Customization Access Policy
        EndpointPolicyRegistry-->>PolicyResolver: Required policy IDs: [policy-123]
        
        PolicyResolver->>PolicyDB: SELECT * FROM tenant_policy_bindings<br/>WHERE tenant_id='rootcode'<br/>AND policy_template_id IN ([policy-123])
        PolicyDB-->>PolicyResolver: ✅ Tenant has policy binding
        
        PolicyResolver->>PolicyDB: Get policy Rego content
        PolicyDB-->>PolicyResolver: Policy: allow if customization_id == "analytics-v2"
        
        PolicyResolver->>OPA: Evaluate policy<br/>Input: {tenant: "rootcode",<br/>customization: "analytics-v2",<br/>path: "/api/v1/analytics/reports"}
        OPA-->>PolicyResolver: Decision: ALLOW ✅
        PolicyResolver-->>Middleware: ✅ Policy evaluation passed
    end
    
    rect rgb(212, 237, 218)
        Note over Middleware,Backend: ROUTING LAYER: Proxy Request
        Middleware->>Backend: Forward request to analytics-service
        Backend-->>Middleware: 200 OK + Response data
        Middleware-->>Client: 200 OK + Response data
    end
```

## 3. Rejection Scenarios

### Scenario A: Missing Customization Subscription

```mermaid
sequenceDiagram
    participant Client
    participant Middleware
    participant CustomizationDB
    
    Client->>Middleware: GET /api/v1/data-export/csv<br/>X-Tenant-ID: rootcode<br/>X-Customization-ID: data-export
    
    rect rgb(248, 215, 218)
        Note over Middleware,CustomizationDB: ❌ FEATURE LAYER REJECTION
        Middleware->>CustomizationDB: Check tenant subscription
        CustomizationDB-->>Middleware: ❌ No active subscription<br/>for 'data-export'
        Middleware-->>Client: 403 Forbidden<br/>{error: "invalid_customization",<br/>message: "Not subscribed"}
    end
```

### Scenario B: Route Not in Customization

```mermaid
sequenceDiagram
    participant Client
    participant Middleware
    participant CustomizationDB
    
    Client->>Middleware: GET /api/v1/premium/feature<br/>X-Tenant-ID: rootcode<br/>X-Customization-ID: analytics-v2
    
    rect rgb(248, 215, 218)
        Note over Middleware,CustomizationDB: ❌ FEATURE LAYER REJECTION
        Middleware->>CustomizationDB: Check if route in customization
        CustomizationDB-->>Middleware: ❌ /premium/feature NOT in analytics-v2
        Middleware-->>Client: 403 Forbidden<br/>{error: "wrong_customization",<br/>message: "Route not in customization"}
    end
```

### Scenario C: Missing Policy Binding

```mermaid
sequenceDiagram
    participant Client
    participant Middleware
    participant CustomizationDB
    participant PolicyDB
    
    Client->>Middleware: GET /api/v1/analytics/reports<br/>X-Tenant-ID: newbie-tenant<br/>X-Customization-ID: analytics-v2
    
    rect rgb(225, 245, 255)
        Middleware->>CustomizationDB: Validate customization
        CustomizationDB-->>Middleware: ✅ Subscription valid
    end
    
    rect rgb(248, 215, 218)
        Note over Middleware,PolicyDB: ❌ SECURITY LAYER REJECTION
        Middleware->>PolicyDB: Check policy bindings
        PolicyDB-->>Middleware: ❌ Tenant has no policy binding<br/>for required policy
        Middleware-->>Client: 403 Forbidden<br/>{error: "missing_policy",<br/>message: "Customization Access Policy required"}
    end
```

### Scenario D: Policy Evaluation Denied

```mermaid
sequenceDiagram
    participant Client
    participant Middleware
    participant PolicyDB
    participant OPA
    
    Client->>Middleware: GET /api/v1/analytics/reports<br/>X-Tenant-ID: rootcode<br/>X-Customization-ID: wrong-id
    
    rect rgb(225, 245, 255)
        Middleware->>PolicyDB: Customization & policies validated ✅
    end
    
    rect rgb(248, 215, 218)
        Note over Middleware,OPA: ❌ SECURITY LAYER REJECTION
        Middleware->>OPA: Evaluate policy<br/>Input: {customization: "wrong-id"}
        OPA-->>Middleware: Decision: DENY ❌<br/>Reason: customization_id mismatch
        Middleware-->>Client: 403 Forbidden<br/>{error: "access_denied",<br/>reason: "customization_id mismatch"}
    end
```

## 4. Database Relationships

```mermaid
erDiagram
    TENANTS ||--o{ TENANT_CUSTOMIZATIONS : subscribes
    CUSTOMIZATIONS ||--o{ TENANT_CUSTOMIZATIONS : has
    CUSTOMIZATIONS ||--o{ CUSTOMIZATION_ROUTES : contains
    
    POLICY_TEMPLATES ||--o{ ENDPOINT_POLICY_MAPPINGS : "required by"
    ENDPOINT_POLICY_MAPPINGS }o--|| CUSTOMIZATIONS : "scoped to"
    
    TENANTS ||--o{ TENANT_POLICY_BINDINGS : has
    POLICY_TEMPLATES ||--o{ TENANT_POLICY_BINDINGS : "bound to"
    POLICY_TEMPLATES ||--o{ POLICY_VERSIONS : generates
    TENANT_POLICY_BINDINGS }o--|| POLICY_VERSIONS : uses
    
    TENANTS {
        uuid id PK
        string name
        string tier
        timestamp created_at
    }
    
    CUSTOMIZATIONS {
        string customization_id PK
        string name
        string version
        boolean is_active
    }
    
    TENANT_CUSTOMIZATIONS {
        uuid id PK
        uuid tenant_id FK
        string customization_id FK
        boolean is_active
        timestamp expires_at
    }
    
    CUSTOMIZATION_ROUTES {
        uuid id PK
        string customization_id FK
        string route_path
        string route_method
        string backend_service
        boolean is_required
    }
    
    POLICY_TEMPLATES {
        uuid id PK
        string name
        string category
        text template_content
        jsonb parameter_schema
    }
    
    ENDPOINT_POLICY_MAPPINGS {
        uuid id PK
        string endpoint_pattern
        string http_method
        uuid policy_template_id FK
        string applies_to_scope
        string customization_id FK
        boolean is_required
        boolean allow_without_policy
    }
    
    TENANT_POLICY_BINDINGS {
        uuid id PK
        uuid tenant_id FK
        uuid policy_template_id FK
        uuid generated_policy_id FK
        string customization_id
        boolean is_default
        boolean is_active
    }
    
    POLICY_VERSIONS {
        uuid id PK
        string name
        string version
        text rego_content
        boolean is_active
    }
```

## 5. Feature vs Security Decision Tree

```mermaid
graph TD
    Start[Request Arrives] --> HasCustomization{Customization ID<br/>in header?}
    
    HasCustomization -->|NO| CheckRequired{Route requires<br/>customization?}
    CheckRequired -->|YES| RejectNoCustom[❌ 403: Customization Required]
    CheckRequired -->|NO| GoToPolicy1[→ Policy Check]
    
    HasCustomization -->|YES| ValidateSub{Valid tenant<br/>subscription?}
    ValidateSub -->|NO| RejectInvalidSub[❌ 403: Invalid Customization]
    ValidateSub -->|YES| CheckRoute{Route in<br/>customization?}
    CheckRoute -->|NO| RejectWrongRoute[❌ 403: Wrong Customization]
    CheckRoute -->|YES| FeaturePass[✅ Feature Check Passed]
    
    FeaturePass --> CheckCommonAPI{Common API<br/>endpoint?}
    GoToPolicy1 --> CheckCommonAPI
    
    CheckCommonAPI -->|YES| AllowNoPolicy[✅ Allow without policy]
    CheckCommonAPI -->|NO| ResolveEndpoint[Get endpoint policies]
    
    ResolveEndpoint --> HasRequired{Required policies<br/>exist?}
    HasRequired -->|NO| AllowNoPolicy2[✅ Allow<br/>no policy required]
    HasRequired -->|YES| CheckBinding{Tenant has<br/>policy bindings?}
    
    CheckBinding -->|NO| RejectNoBinding[❌ 403: Missing Policy Binding]
    CheckBinding -->|YES| EvaluateOPA[Evaluate with OPA]
    
    EvaluateOPA --> OPADecision{OPA Decision}
    OPADecision -->|ALLOW| Success[✅ 200: Request Allowed]
    OPADecision -->|DENY| RejectPolicy[❌ 403: Policy Denied]
    
    style FeaturePass fill:#d4edda
    style AllowNoPolicy fill:#d4edda
    style AllowNoPolicy2 fill:#d4edda
    style Success fill:#d4edda
    style RejectNoCustom fill:#f8d7da
    style RejectInvalidSub fill:#f8d7da
    style RejectWrongRoute fill:#f8d7da
    style RejectNoBinding fill:#f8d7da
    style RejectPolicy fill:#f8d7da
```

## 6. Layer Responsibilities

```mermaid
graph LR
    subgraph "CUSTOMIZATION LAYER<br/>(What features exist)"
        C1[Define Routes]
        C2[Tenant Subscriptions]
        C3[Route Catalog]
        C4[Feature Toggles]
        C5[Version Management]
    end
    
    subgraph "POLICY LAYER<br/>(Who can access)"
        P1[Access Rules]
        P2[Authorization Logic]
        P3[Tenant Bindings]
        P4[OPA Evaluation]
        P5[Security Enforcement]
    end
    
    subgraph "INTEGRATION<br/>(How they work together)"
        I1[Endpoint-Policy Mapping]
        I2[Customization-Scoped Policies]
        I3[Default Enforcement]
        I4[Priority Resolution]
    end
    
    C1 --> I1
    C2 --> I2
    P1 --> I1
    P3 --> I2
    P4 --> I3
    P5 --> I4
    
    style C1 fill:#e1f5ff
    style C2 fill:#e1f5ff
    style C3 fill:#e1f5ff
    style C4 fill:#e1f5ff
    style C5 fill:#e1f5ff
    style P1 fill:#fff4e1
    style P2 fill:#fff4e1
    style P3 fill:#fff4e1
    style P4 fill:#fff4e1
    style P5 fill:#fff4e1
    style I1 fill:#d4edda
    style I2 fill:#d4edda
    style I3 fill:#d4edda
    style I4 fill:#d4edda
```

## 7. Data Flow Comparison

### Customization Data Flow
```mermaid
graph LR
    A[Product Team<br/>Defines Features] --> B[customization_routes<br/>Table]
    B --> C[Tenant Subscribes<br/>Purchase]
    C --> D[tenant_customizations<br/>Table]
    D --> E[Routes Available<br/>for Tenant]
    E --> F[Middleware<br/>Route Validation]
    
    style A fill:#e1f5ff
    style B fill:#e1f5ff
    style C fill:#e1f5ff
    style D fill:#e1f5ff
    style E fill:#e1f5ff
    style F fill:#e1f5ff
```

### Policy Data Flow
```mermaid
graph LR
    A[Security Team<br/>Defines Rules] --> B[policy_templates<br/>Table]
    B --> C[Tenant Gets Policy<br/>Assignment]
    C --> D[tenant_policy_bindings<br/>Table]
    D --> E[Policy Generated<br/>with Parameters]
    E --> F[policy_versions<br/>Table]
    F --> G[OPA Evaluation<br/>Runtime]
    
    style A fill:#fff4e1
    style B fill:#fff4e1
    style C fill:#fff4e1
    style D fill:#fff4e1
    style E fill:#fff4e1
    style F fill:#fff4e1
    style G fill:#fff4e1
```

## 8. Real-World Example Flow

```mermaid
sequenceDiagram
    autonumber
    participant PM as Product Manager
    participant SecTeam as Security Team
    participant DB as Database
    participant Tenant as Rootcode Tenant
    participant API as API Request
    participant MW as Middleware
    
    Note over PM,SecTeam: SETUP PHASE
    
    rect rgb(225, 245, 255)
        Note over PM,DB: Product Manager: Define Features
        PM->>DB: CREATE customization "analytics-v2"
        PM->>DB: ADD route "/api/v1/analytics/reports"
        PM->>DB: ADD route "/api/v1/analytics/dashboard"
    end
    
    rect rgb(255, 244, 225)
        Note over SecTeam,DB: Security Team: Define Access Rules
        SecTeam->>DB: CREATE policy template<br/>"Customization Access Policy"
        SecTeam->>DB: LINK policy to analytics endpoints<br/>in endpoint_policy_mappings
    end
    
    Note over Tenant,DB: TENANT ONBOARDING
    
    rect rgb(225, 245, 255)
        Note over Tenant,DB: Tenant: Subscribe to Features
        Tenant->>DB: Subscribe to "analytics-v2"<br/>(Purchase customization)
        DB-->>Tenant: Subscription active
    end
    
    rect rgb(255, 244, 225)
        Note over Tenant,DB: Admin: Assign Policies
        Tenant->>DB: Create policy binding<br/>for "Customization Access Policy"
        DB->>DB: Generate policy version<br/>with tenant parameters
        DB-->>Tenant: Policy active
    end
    
    Note over API,MW: RUNTIME PHASE
    
    rect rgb(212, 237, 218)
        Note over API,MW: Request with Both Validations
        API->>MW: GET /api/v1/analytics/reports<br/>X-Customization-ID: analytics-v2
        
        MW->>DB: Check customization subscription
        DB-->>MW: ✅ Valid subscription
        
        MW->>DB: Check route in customization
        DB-->>MW: ✅ Route exists
        
        MW->>DB: Get required policies for endpoint
        DB-->>MW: Needs "Customization Access Policy"
        
        MW->>DB: Check tenant has policy
        DB-->>MW: ✅ Policy bound
        
        MW->>MW: Evaluate policy with OPA
        MW-->>API: ✅ 200 OK + Data
    end
```

## 9. Benefits Visualization

```mermaid
mindmap
  root((Policy + Customization<br/>Architecture))
    Separation of Concerns
      Feature management independent
      Security rules independent
      Different teams manage
      Clear responsibilities
    Flexibility
      Add features without code
      Change policies without deployment
      A/B testing support
      Gradual rollouts
    Reusability
      One customization, many tenants
      One policy, many tenants
      Template-based approach
      Reduced duplication
    Scalability
      Database-driven configuration
      No code changes needed
      Easy tenant onboarding
      Multi-tenant by design
    Security
      Layered defense
      Fine-grained control
      Audit trail complete
      Policy versioning
    Business Value
      Faster feature delivery
      Flexible pricing models
      Custom tier support
      White-label capability
```

## 10. Without vs With Architecture

### Without Separation (Monolithic)
```mermaid
graph TD
    Request[Request] --> Code{Hard-coded Logic}
    Code -->|tenant == "rootcode"<br/>AND tier == "premium"| Allow1[Allow analytics]
    Code -->|tenant == "acme"<br/>AND tier == "enterprise"| Allow2[Allow analytics + export]
    Code -->|else| Deny[Deny]
    
    Problems[❌ PROBLEMS:<br/>- Can't reuse logic<br/>- Code changes for each tenant<br/>- No flexibility<br/>- Deployment for every change]
    
    style Code fill:#f8d7da
    style Problems fill:#f8d7da
```

### With Separation (Modular)
```mermaid
graph TD
    Request[Request] --> Layer1[Customization Layer<br/>Check subscription]
    Layer1 --> Check1{Has subscription?}
    Check1 -->|YES| Layer2[Policy Layer<br/>Check access rules]
    Check1 -->|NO| Deny1[Deny]
    
    Layer2 --> Check2{Policy allows?}
    Check2 -->|YES| Success[Allow]
    Check2 -->|NO| Deny2[Deny]
    
    Benefits[✅ BENEFITS:<br/>- Reusable across tenants<br/>- Database configuration<br/>- No code changes<br/>- Instant updates]
    
    style Layer1 fill:#e1f5ff
    style Layer2 fill:#fff4e1
    style Success fill:#d4edda
    style Benefits fill:#d4edda
```

---

## Summary

**Key Takeaways:**

1. **Customizations** = Product catalog (what routes exist)
2. **Policies** = Security rules (who can access)
3. Both layers are **independent** but **work together**
4. **Customization check happens first** (no point checking security if feature doesn't exist)
5. **Policy check happens second** (feature exists, but is access allowed?)
6. **Database-driven** = No code deployment for changes
7. **Reusable** = Same customization/policy for multiple tenants
8. **Flexible** = Easy to add features, change rules, onboard tenants

This separation enables a **true multi-tenant SaaS architecture** where:
- Features can be sold as packages (customizations)
- Security is enforced consistently (policies)
- Each tenant gets their own configuration
- No code changes needed for tenant-specific needs

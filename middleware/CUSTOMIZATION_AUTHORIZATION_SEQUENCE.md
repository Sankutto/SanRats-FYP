# Customization Authorization - Sequence Diagrams

## Scenario 1: Successful Request (Tenant Has Required Customization)

```mermaid
sequenceDiagram
    participant Frontend
    participant Middleware
    participant AuthMiddleware
    participant CustomizationValidator
    participant Database
    participant VersionDetector
    participant Redis
    participant Backend

    Frontend->>Middleware: GET /api/analytics/advanced<br/>X-Tenant-ID: tenant-123<br/>X-Customization-ID: analytics-v2<br/>X-API-Version: 2.0.0
    
    Middleware->>AuthMiddleware: Authenticate Request
    AuthMiddleware->>Database: Verify Tenant
    Database-->>AuthMiddleware: Tenant Valid
    AuthMiddleware-->>Middleware: tenant_id set in context
    
    Middleware->>Database: Find Route<br/>(path=/api/analytics/advanced, method=GET)
    Database-->>Middleware: Route Found<br/>required_customization_ids: ["analytics-v2"]
    
    Middleware->>CustomizationValidator: ValidateBulkCustomizationAccess<br/>(tenant-123, ["analytics-v2"])
    CustomizationValidator->>Database: SELECT * FROM customization_version_bindings<br/>WHERE tenant_id='tenant-123'<br/>AND customization_id IN ('analytics-v2')<br/>AND is_active=true
    Database-->>CustomizationValidator: Binding Found<br/>{id: 1, is_active: true, expires_at: null}
    CustomizationValidator-->>Middleware: ✅ Authorization Successful
    
    Middleware->>VersionDetector: CheckVersionMismatch<br/>(tenant-123, analytics-v2, 2.0.0)
    VersionDetector->>Redis: GET version:binding:tenant-123:analytics-v2
    Redis-->>VersionDetector: "2.0.0"
    Note over VersionDetector: Version Match ✅<br/>Expected: 2.0.0<br/>Requested: 2.0.0
    VersionDetector-->>Middleware: No Mismatch
    
    Middleware->>Backend: Forward Request<br/>GET /analytics/advanced
    Backend-->>Middleware: 200 OK<br/>{analytics data}
    
    Middleware-->>Frontend: 200 OK<br/>{analytics data}
```

## Scenario 2: Denied - Missing Required Customization

```mermaid
sequenceDiagram
    participant Frontend
    participant Middleware
    participant AuthMiddleware
    participant CustomizationValidator
    participant Database

    Frontend->>Middleware: GET /api/premium/dashboard<br/>X-Tenant-ID: tenant-456<br/>X-API-Version: 1.0.0
    
    Middleware->>AuthMiddleware: Authenticate Request
    AuthMiddleware->>Database: Verify Tenant
    Database-->>AuthMiddleware: Tenant Valid
    AuthMiddleware-->>Middleware: tenant_id set in context
    
    Middleware->>Database: Find Route<br/>(path=/api/premium/dashboard, method=GET)
    Database-->>Middleware: Route Found<br/>required_customization_ids: ["premium-features"]
    
    Middleware->>CustomizationValidator: ValidateBulkCustomizationAccess<br/>(tenant-456, ["premium-features"])
    CustomizationValidator->>Database: SELECT * FROM customization_version_bindings<br/>WHERE tenant_id='tenant-456'<br/>AND customization_id IN ('premium-features')<br/>AND is_active=true
    Database-->>CustomizationValidator: ❌ No Records Found
    
    Note over CustomizationValidator: Tenant Missing Customization!<br/>missing_customizations: ["premium-features"]
    
    CustomizationValidator-->>Middleware: ❌ HTTP 403 Forbidden
    
    Middleware-->>Frontend: 403 Forbidden<br/>{<br/>  "error": {<br/>    "code": "CUSTOMIZATION_NOT_AUTHORIZED",<br/>    "message": "This endpoint requires customizations...",<br/>    "details": {<br/>      "missing_customizations": ["premium-features"]<br/>    }<br/>  }<br/>}
    
    Note over Frontend: Show Upgrade Modal
```

## Scenario 3: Denied - Expired Customization

```mermaid
sequenceDiagram
    participant Frontend
    participant Middleware
    participant AuthMiddleware
    participant CustomizationValidator
    participant Database

    Frontend->>Middleware: POST /api/export/bulk<br/>X-Tenant-ID: tenant-789<br/>X-Customization-ID: data-export
    
    Middleware->>AuthMiddleware: Authenticate Request
    AuthMiddleware-->>Middleware: tenant_id set in context
    
    Middleware->>Database: Find Route<br/>(path=/api/export/bulk, method=POST)
    Database-->>Middleware: Route Found<br/>required_customization_ids: ["data-export"]
    
    Middleware->>CustomizationValidator: ValidateBulkCustomizationAccess<br/>(tenant-789, ["data-export"])
    CustomizationValidator->>Database: SELECT * FROM customization_version_bindings<br/>WHERE tenant_id='tenant-789'<br/>AND customization_id IN ('data-export')<br/>AND is_active=true
    Database-->>CustomizationValidator: Binding Found<br/>{id: 42, is_active: true, expires_at: "2025-11-20"}
    
    Note over CustomizationValidator: Check Expiration<br/>expires_at: 2025-11-20<br/>now: 2025-11-29<br/>❌ EXPIRED!
    
    CustomizationValidator-->>Middleware: ❌ HTTP 403 Forbidden
    
    Middleware-->>Frontend: 403 Forbidden<br/>{<br/>  "error": {<br/>    "code": "CUSTOMIZATION_EXPIRED",<br/>    "message": "This customization has expired...",<br/>    "details": {<br/>      "customization_id": "data-export",<br/>      "expired_at": "2025-11-20T00:00:00Z"<br/>    }<br/>  }<br/>}
    
    Note over Frontend: Show Renewal Prompt
```

## Scenario 4: Version Mismatch Detection (After Authorization)

```mermaid
sequenceDiagram
    participant Frontend
    participant Middleware
    participant CustomizationValidator
    participant Database
    participant VersionDetector
    participant Redis
    participant MismatchQueue
    participant Backend

    Frontend->>Middleware: POST /api/reports/generate<br/>X-Tenant-ID: tenant-999<br/>X-Customization-ID: reporting-pro<br/>X-API-Version: 1.5.0
    
    Note over Middleware: Authentication & Route Matching (omitted)
    
    Middleware->>CustomizationValidator: ValidateBulkCustomizationAccess<br/>(tenant-999, ["reporting-pro"])
    CustomizationValidator->>Database: Check Customization
    Database-->>CustomizationValidator: ✅ Active & Valid
    CustomizationValidator-->>Middleware: ✅ Authorized
    
    Middleware->>VersionDetector: CheckVersionMismatch<br/>(tenant-999, reporting-pro, 1.5.0)
    VersionDetector->>Redis: GET version:binding:tenant-999:reporting-pro
    Redis-->>VersionDetector: "2.0.0" (expected version)
    
    Note over VersionDetector: ⚠️ Version Mismatch!<br/>Expected: 2.0.0<br/>Requested: 1.5.0<br/>Severity: HIGH
    
    VersionDetector->>MismatchQueue: LPUSH version:mismatch:queue<br/>{tenant: tenant-999, expected: 2.0.0, requested: 1.5.0}
    Note over MismatchQueue: Event queued for<br/>async processing
    
    VersionDetector-->>Middleware: ⚠️ Mismatch Logged (fail-open)
    
    Note over Middleware: Continue Processing<br/>(Mismatch logged but doesn't block request)
    
    Middleware->>Backend: Forward Request<br/>POST /reports/generate<br/>Version: 1.5.0
    Backend-->>Middleware: 200 OK<br/>{report generated}
    
    Middleware-->>Frontend: 200 OK<br/>{report generated}
    
    Note over Frontend: Request succeeds<br/>(version mismatch tracked in background)
```

## Scenario 5: Multiple Customizations Required

```mermaid
sequenceDiagram
    participant Frontend
    participant Middleware
    participant CustomizationValidator
    participant Database

    Frontend->>Middleware: POST /api/intelligence/predict<br/>X-Tenant-ID: tenant-111
    
    Note over Middleware: Authentication (omitted)
    
    Middleware->>Database: Find Route
    Database-->>Middleware: Route Found<br/>required_customization_ids:<br/>["ai-engine", "premium-features", "data-export"]
    
    Middleware->>CustomizationValidator: ValidateBulkCustomizationAccess<br/>(tenant-111, ["ai-engine", "premium-features", "data-export"])
    
    CustomizationValidator->>Database: SELECT * FROM customization_version_bindings<br/>WHERE tenant_id='tenant-111'<br/>AND customization_id IN ('ai-engine', 'premium-features', 'data-export')<br/>AND is_active=true
    
    Database-->>CustomizationValidator: Found 2 Bindings:<br/>- ai-engine (active, no expiry)<br/>- premium-features (active, no expiry)
    
    Note over CustomizationValidator: Check Coverage<br/>Required: 3 customizations<br/>Found: 2 customizations<br/>Missing: ["data-export"]
    
    CustomizationValidator-->>Middleware: ❌ HTTP 403 Forbidden
    
    Middleware-->>Frontend: 403 Forbidden<br/>{<br/>  "error": {<br/>    "code": "CUSTOMIZATIONS_NOT_AUTHORIZED",<br/>    "message": "This endpoint requires customizations...",<br/>    "details": {<br/>      "missing_customizations": ["data-export"]<br/>    }<br/>  }<br/>}
```

## Scenario 6: Graceful Degradation (Allow Without Customization)

```mermaid
sequenceDiagram
    participant Frontend
    participant Middleware
    participant CustomizationValidator
    participant Database
    participant Backend

    Frontend->>Middleware: GET /api/export/csv<br/>X-Tenant-ID: tenant-222
    
    Note over Middleware: Authentication (omitted)
    
    Middleware->>Database: Find Route
    Database-->>Middleware: Route Found<br/>required_customization_ids: ["data-export"]<br/>allow_without_customization: true
    
    Note over Middleware: Check allow_without_customization<br/>✅ true = Skip validation
    
    Middleware-->>Middleware: Skip CustomizationValidator<br/>(graceful degradation enabled)
    
    Middleware->>Backend: Forward Request<br/>GET /export/csv
    
    Note over Backend: Backend provides<br/>limited functionality<br/>(e.g., CSV only, 1000 rows max)
    
    Backend-->>Middleware: 200 OK<br/>{limited export data}
    
    Middleware-->>Frontend: 200 OK<br/>{limited export data}
    
    Note over Frontend: Request succeeds<br/>with reduced features
```

## Component Interaction Overview

```mermaid
graph TB
    A[Frontend Request] --> B{Auth Middleware}
    B -->|Valid| C{Find Route}
    B -->|Invalid| Z1[401 Unauthorized]
    C -->|Found| D{Has required_customization_ids?}
    C -->|Not Found| Z2[404 Not Found]
    D -->|Yes & !allow_without| E[CustomizationValidator]
    D -->|No or allow_without| H[Version Detector]
    E -->|Query DB| F{Tenant Has Customizations?}
    F -->|All Active & Valid| H
    F -->|Missing| Z3[403 CUSTOMIZATION_NOT_AUTHORIZED]
    F -->|Expired| Z4[403 CUSTOMIZATION_EXPIRED]
    H -->|Check Redis| I{Version Match?}
    I -->|Match| J[Backend Selection]
    I -->|Mismatch| K[Log to Queue]
    K --> J
    J --> L[Circuit Breaker]
    L -->|Open| Z5[503 Circuit Breaker Open]
    L -->|Closed| M[Forward to Backend]
    M --> N[Backend Response]
    N --> O[Return to Frontend]
    
    style E fill:#ff9
    style F fill:#f99
    style Z3 fill:#f66
    style Z4 fill:#f66
    style O fill:#9f9
```

## Performance Timeline

```mermaid
gantt
    title Request Processing Timeline (Successful Request)
    dateFormat X
    axisFormat %L ms

    section Authentication
    Verify Tenant           :0, 2
    
    section Route Matching
    Find Route in DB        :2, 5
    
    section Customization Check
    Query Bindings          :5, 7
    Validate Expiration     :7, 8
    
    section Version Detection
    Redis Lookup            :8, 9
    
    section Backend
    Select Backend          :9, 10
    Circuit Breaker Check   :10, 11
    Forward Request         :11, 50
    Backend Processing      :50, 200
    
    section Response
    Return to Client        :200, 202
```

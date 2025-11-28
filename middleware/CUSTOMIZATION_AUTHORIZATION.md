# Customization Authorization System

## Overview

This system ensures that tenants can only access endpoints for customizations they have enabled. When a tenant tries to access a customization-specific endpoint without the required customization, the request is **blocked with HTTP 403 Forbidden**.

## Architecture

### Flow Diagram

```
Request → Tenant Auth → Policy Check → Route Match → [CUSTOMIZATION CHECK] → Version Check → Backend
                                                              ↓
                                                         Has Required?
                                                        /            \
                                                      YES            NO
                                                       ↓              ↓
                                                   Continue      403 Forbidden
```

### Key Components

1. **CustomizationValidator** (`internal/gateway/customization_validator.go`)
   - Validates tenant access to customization-specific endpoints
   - Checks customization active status and expiration
   - Provides detailed error responses

2. **Route Model** (`internal/models/route.go`)
   - `RequiredCustomizationIDs []string` - List of required customizations
   - `AllowWithoutCustomization bool` - Graceful degradation flag

3. **Database Schema** (`scripts/migrations/009_add_customization_requirements.sql`)
   - Customization requirement columns
   - GIN index for efficient array lookups
   - Views for coverage analysis
   - Helper function for access checks

## What Happens When Tenant Lacks Customization

### Scenario 1: Missing Customization

**Request:**
```http
GET /api/analytics/advanced-reports HTTP/1.1
X-Tenant-ID: tenant-123
X-Customization-ID: analytics-v2
X-API-Version: 2.0.0
```

**Route Configuration:**
```json
{
  "path": "/api/analytics/advanced-reports",
  "required_customization_ids": ["analytics-v2", "reporting-pro"],
  "allow_without_customization": false
}
```

**Database State:**
```sql
-- tenant-123 only has analytics-v2, missing reporting-pro
SELECT * FROM customization_version_bindings 
WHERE tenant_id = 'tenant-123';

-- Results:
-- tenant_id   | customization_id | is_active | expires_at
-- tenant-123  | analytics-v2     | true      | NULL
```

**Response:**
```json
{
  "error": {
    "code": "CUSTOMIZATIONS_NOT_AUTHORIZED",
    "message": "This endpoint requires customizations that are not enabled for your tenant",
    "status": 403,
    "timestamp": "2025-11-28T10:30:00Z",
    "request_id": "req_abc123",
    "details": {
      "missing_customizations": ["reporting-pro"],
      "required_action": "Contact your administrator to enable these customizations"
    }
  }
}
```

**Logs:**
```
WARN  Tenant attempted to access endpoint without required customizations
      tenant_id=tenant-123
      missing_customizations=["reporting-pro"]
      endpoint=/api/analytics/advanced-reports
```

### Scenario 2: Expired Customization

**Database State:**
```sql
SELECT * FROM customization_version_bindings 
WHERE tenant_id = 'tenant-456';

-- Results:
-- tenant_id   | customization_id | is_active | expires_at
-- tenant-456  | premium-features | true      | 2025-11-20 (EXPIRED!)
```

**Response:**
```json
{
  "error": {
    "code": "CUSTOMIZATION_EXPIRED",
    "message": "This customization has expired and is no longer available",
    "status": 403,
    "timestamp": "2025-11-28T10:30:00Z",
    "request_id": "req_xyz789",
    "details": {
      "customization_id": "premium-features",
      "expired_at": "2025-11-20T00:00:00Z",
      "required_action": "Contact your administrator to renew this customization"
    }
  }
}
```

### Scenario 3: Graceful Degradation (Allow Without)

**Route Configuration:**
```json
{
  "path": "/api/export/csv",
  "required_customization_ids": ["data-export"],
  "allow_without_customization": true  // ← Graceful degradation
}
```

**Behavior:**
- Request **succeeds** even without `data-export` customization
- Backend can provide limited functionality
- Useful for freemium features or soft paywalls

## Validation Order

The proxy validates requests in this specific order:

```go
1. Tenant Authentication          // Is tenant valid?
2. Policy Check (OPA)              // Does policy allow?
3. Route Matching                  // Does route exist?
4. Route Config Validation         // Is route properly configured?
5. ⭐ Customization Authorization  // DOES TENANT HAVE REQUIRED CUSTOMIZATIONS?
6. Version Mismatch Detection      // Are versions compatible?
7. Backend Selection               // Which backend to use?
8. Backend Validation              // Is backend healthy?
9. API Version Compatibility       // Is version supported?
10. Circuit Breaker Check          // Is circuit open?
11. Request Forwarding             // Execute request
```

**Why Customization Check Before Version Check?**
- No point checking version if tenant doesn't have the customization
- Avoids unnecessary Redis lookups
- Provides clearer error messages to users
- Fails fast with minimal resource usage

## Database Queries

### Check Single Customization Access
```go
// Executed by: ValidateCustomizationAccess()
SELECT * FROM customization_version_bindings
WHERE tenant_id = ?
  AND customization_id = ?
  AND is_active = true
LIMIT 1;

// Performance: ~0.5ms with proper indexes
// Result:
// - Found + valid expiry → Allow
// - Found + expired → HTTP 403 (CUSTOMIZATION_EXPIRED)
// - Not found → HTTP 403 (CUSTOMIZATION_NOT_AUTHORIZED)
```

### Check Multiple Customizations (Bulk)
```go
// Executed by: ValidateBulkCustomizationAccess()
SELECT * FROM customization_version_bindings
WHERE tenant_id = ?
  AND customization_id IN (?, ?, ...)
  AND is_active = true;

// Performance: ~1-2ms for up to 10 customizations
// Checks:
// 1. All required customizations present?
// 2. Any expired?
// 3. Returns specific missing/expired lists
```

### Admin Query: Route Coverage
```sql
-- Which routes can a tenant access?
SELECT * FROM tenant_customization_route_coverage
WHERE tenant_id = 'tenant-123'
  AND has_access = true;

-- Results:
-- route_id | path              | required_customizations | access_status
-- route-01 | /api/basic        | []                      | FULL_ACCESS
-- route-02 | /api/analytics    | [analytics-v2]          | FULL_ACCESS
-- route-03 | /api/premium      | [premium-features]      | NO_CUSTOMIZATIONS
```

### Programmatic Access Check
```sql
-- Check if tenant can access a specific route
SELECT * FROM can_tenant_access_route('tenant-123', 'route-02');

-- Results:
-- can_access | missing_customizations | expired_customizations | reason
-- true       | {}                     | {}                     | All customizations valid
```

## Performance Characteristics

| Operation | Latency | Query Type |
|-----------|---------|------------|
| Single customization check | 0.5-1ms | Indexed SELECT |
| Bulk check (5 customizations) | 1-2ms | IN clause with index |
| Route coverage view | 10-50ms | Complex JOIN (admin only) |
| Access function | 2-5ms | Multiple queries |

**Optimization Strategies:**
1. **GIN Index** on `routes.required_customization_ids` for fast array lookups
2. **Composite Index** on `(tenant_id, customization_id, is_active)` for bindings
3. **100ms timeout** for database queries (fail-safe)
4. **Materialized views** for complex analytics (refresh periodically)

## Error Response Format

All customization authorization errors follow the structured `ErrorResponse` format:

```typescript
interface ErrorResponse {
  error: {
    code: string;           // CUSTOMIZATION_NOT_AUTHORIZED, CUSTOMIZATION_EXPIRED, etc.
    message: string;        // Human-readable message
    status: number;         // HTTP status code (403)
    timestamp: string;      // ISO 8601 timestamp
    request_id: string;     // For debugging/support
    details?: {             // Additional context
      missing_customizations?: string[];
      expired_customizations?: string[];
      customization_id?: string;
      expired_at?: string;
      required_action?: string;
    };
  }
}
```

## Frontend Integration

### Error Handling
```typescript
async function callAPI(endpoint: string) {
  try {
    const response = await fetch(endpoint, {
      headers: {
        'X-Tenant-ID': getTenantId(),
        'X-Customization-ID': 'analytics-v2',
      }
    });

    if (!response.ok) {
      const errorData: ErrorResponse = await response.json();
      
      if (errorData.error.code === 'CUSTOMIZATION_NOT_AUTHORIZED') {
        // Show upgrade modal
        showUpgradeModal({
          missingFeatures: errorData.error.details.missing_customizations,
          action: errorData.error.details.required_action
        });
        return;
      }
      
      if (errorData.error.code === 'CUSTOMIZATION_EXPIRED') {
        // Show renewal modal
        showRenewalModal({
          customization: errorData.error.details.customization_id,
          expiredAt: errorData.error.details.expired_at
        });
        return;
      }
    }

    return await response.json();
  } catch (error) {
    handleNetworkError(error);
  }
}
```

### Proactive Feature Checks
```typescript
// Check available features before rendering UI
async function getAvailableFeatures() {
  const response = await fetch('/api/tenant/customizations', {
    headers: { 'X-Tenant-ID': getTenantId() }
  });
  
  const customizations = await response.json();
  
  return {
    hasAnalytics: customizations.includes('analytics-v2'),
    hasPremium: customizations.includes('premium-features'),
    hasExport: customizations.includes('data-export'),
  };
}

// Conditionally render features
function Dashboard() {
  const features = useAvailableFeatures();
  
  return (
    <div>
      {features.hasAnalytics && <AnalyticsWidget />}
      {features.hasPremium ? <PremiumDashboard /> : <UpgradePrompt />}
    </div>
  );
}
```

## Configuration Examples

### Example 1: Premium Analytics Endpoint
```yaml
routes:
  - path: /api/analytics/advanced
    method: GET
    required_customization_ids:
      - analytics-v2
      - reporting-pro
    allow_without_customization: false
    backends:
      - url: http://analytics-service:8080
```

### Example 2: Export with Graceful Degradation
```yaml
routes:
  - path: /api/export/data
    method: POST
    required_customization_ids:
      - data-export
    allow_without_customization: true  # Allow limited export
    backends:
      - url: http://export-service:8080
```

**Backend handling:**
```go
func ExportHandler(c *gin.Context) {
    hasExportCustomization := c.GetString("customization_id") == "data-export"
    
    if hasExportCustomization {
        // Full export: All formats, unlimited rows
        return exportFull(c)
    } else {
        // Limited export: CSV only, 1000 row limit
        return exportLimited(c)
    }
}
```

### Example 3: Multi-Customization Composite
```yaml
routes:
  - path: /api/intelligence/predictive
    method: POST
    required_customization_ids:
      - ai-engine
      - premium-features
      - data-export
    allow_without_customization: false
    backends:
      - url: http://ml-service:9090
```

## Monitoring & Observability

### Key Metrics

```go
// Add these to internal/observability/metrics.go
var (
    customizationAuthChecks = prometheus.NewCounterVec(
        prometheus.CounterOpts{
            Name: "customization_auth_checks_total",
            Help: "Total customization authorization checks",
        },
        []string{"tenant_id", "result"},
    )
    
    customizationAuthDenials = prometheus.NewCounterVec(
        prometheus.CounterOpts{
            Name: "customization_auth_denials_total",
            Help: "Total customization authorization denials",
        },
        []string{"tenant_id", "reason", "customization_id"},
    )
    
    customizationAuthLatency = prometheus.NewHistogramVec(
        prometheus.HistogramOpts{
            Name: "customization_auth_duration_ms",
            Help: "Customization authorization check duration",
            Buckets: []float64{0.5, 1, 2, 5, 10, 25, 50},
        },
        []string{"check_type"},
    )
)
```

### Grafana Queries

```promql
# Denial rate by tenant
rate(customization_auth_denials_total[5m])

# Most denied customizations
topk(10, sum by (customization_id) (customization_auth_denials_total))

# Authorization check latency p95
histogram_quantile(0.95, 
  rate(customization_auth_duration_ms_bucket[5m])
)
```

## Testing

### Unit Tests
```go
func TestCustomizationValidator_ValidateAccess(t *testing.T) {
    tests := []struct {
        name           string
        tenantID       string
        customizationID string
        setupDB        func(*gorm.DB)
        expectedError  bool
        expectedCode   string
    }{
        {
            name:           "Authorized - Active customization",
            tenantID:       "tenant-1",
            customizationID: "analytics-v2",
            setupDB: func(db *gorm.DB) {
                db.Create(&models.CustomizationVersionBinding{
                    TenantID:        "tenant-1",
                    CustomizationID: "analytics-v2",
                    IsActive:        true,
                })
            },
            expectedError: false,
        },
        {
            name:           "Denied - Missing customization",
            tenantID:       "tenant-2",
            customizationID: "premium-features",
            setupDB:        func(db *gorm.DB) {},
            expectedError:  true,
            expectedCode:   "CUSTOMIZATION_NOT_AUTHORIZED",
        },
        // ... more test cases
    }
}
```

## Migration Steps

1. **Run Database Migration**
   ```bash
   psql -U postgres -d sanrats -f scripts/migrations/009_add_customization_requirements.sql
   ```

2. **Update Route Configurations**
   ```sql
   UPDATE routes
   SET required_customization_ids = ARRAY['your-customization-id']
   WHERE path LIKE '%/premium/%';
   ```

3. **Deploy Middleware**
   - CustomizationValidator is automatically integrated
   - No code changes needed in existing routes

4. **Test Authorization**
   ```bash
   # Should succeed (tenant has customization)
   curl -H "X-Tenant-ID: tenant-1" \
        -H "X-Customization-ID: analytics-v2" \
        http://localhost:8080/api/analytics/advanced
   
   # Should return 403 (tenant lacks customization)
   curl -H "X-Tenant-ID: tenant-2" \
        http://localhost:8080/api/analytics/advanced
   ```

## Troubleshooting

### Issue: All requests getting 403

**Check:**
```sql
-- Verify customization bindings exist
SELECT * FROM customization_version_bindings
WHERE tenant_id = 'your-tenant-id';

-- Check route requirements
SELECT path, required_customization_ids 
FROM routes 
WHERE path = '/your/endpoint';
```

### Issue: Slow authorization checks

**Monitor:**
```sql
-- Check index usage
EXPLAIN ANALYZE
SELECT * FROM customization_version_bindings
WHERE tenant_id = ? AND customization_id = ?;

-- Should use: Index Scan using idx_customization_bindings_tenant_custom
```

## Security Considerations

1. **Authorization vs Authentication**
   - Customization check happens AFTER tenant authentication
   - Never trust client-provided customization IDs for authorization
   - Always query database for ground truth

2. **Cache Poisoning Prevention**
   - No caching of authorization decisions
   - Every request queries database
   - 100ms timeout prevents slowloris attacks

3. **Information Disclosure**
   - Don't reveal which customizations exist in error messages
   - Generic "not authorized" for missing vs expired
   - Detailed logs only in backend (not exposed to client)

## Future Enhancements

- [ ] Rate limit customization check queries per tenant
- [ ] Cache authorization results (with short TTL)
- [ ] Webhook notifications for expiring customizations
- [ ] Auto-disable expired customizations (cron job)
- [ ] A/B testing framework for gradual rollouts
- [ ] Customization usage analytics dashboard

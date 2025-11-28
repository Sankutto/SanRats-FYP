# API Specifications: Version-Aware Schema Validation Middleware

## Document Information
- **Project**: SAN-RATS Middleware Component
- **Version**: 1.0
- **Date**: November 2025
- **Status**: Specification Phase

---

## Table of Contents
1. [API Overview](#api-overview)
2. [Schema Registry API](#schema-registry-api)
3. [CI/CD Webhook API](#cicd-webhook-api)
4. [Version Management API](#version-management-api)
5. [Policy Management API](#policy-management-api)
6. [Admin API](#admin-api)
7. [Authentication](#authentication)
8. [Error Codes](#error-codes)

---

## 1. API Overview

### Base URLs
```
Internal APIs:  http://localhost:8080/internal
Admin APIs:     http://localhost:8080/admin
Webhooks:       http://localhost:8080/webhooks
Public APIs:    http://localhost:8080/api
```

### Common Headers
```
Content-Type: application/json
X-Request-ID: <uuid>
X-Tenant-ID: <uuid>
Authorization: Bearer <token>
```

### Version Negotiation Headers
```
Accept-Version: v2
X-API-Version: 2.0.0
```

---

## 2. Schema Registry API

### 2.1 Register Schema

**POST** `/internal/schemas`

Register a new OpenAPI schema version.

**Request**:
```json
{
  "service_name": "user-service",
  "version": "2.0.0",
  "api_version": "v2",
  "openapi_spec": {
    "openapi": "3.0.0",
    "info": {
      "title": "User Service API",
      "version": "2.0.0"
    },
    "paths": {
      "/users": {
        "get": {
          "responses": {
            "200": {
              "description": "List of users"
            }
          }
        }
      }
    }
  },
  "registered_by": "ci-cd-pipeline"
}
```

**Response** (201 Created):
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "service_name": "user-service",
  "version": "2.0.0",
  "api_version": "v2",
  "schema_hash": "a3f5c8d...",
  "registered_at": "2025-11-20T10:30:00Z",
  "is_active": true
}
```

**Error** (400 Bad Request):
```json
{
  "error": "invalid_schema",
  "message": "OpenAPI spec validation failed",
  "details": {
    "field": "paths",
    "issue": "required field missing"
  }
}
```

---

### 2.2 Get Schema

**GET** `/internal/schemas/:service/:version`

Retrieve a specific schema version.

**Response** (200 OK):
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "service_name": "user-service",
  "version": "2.0.0",
  "api_version": "v2",
  "openapi_spec": { /* Full OpenAPI spec */ },
  "schema_hash": "a3f5c8d...",
  "breaking_changes": ["removed_field_phone"],
  "previous_version": "1.5.0",
  "registered_at": "2025-11-20T10:30:00Z"
}
```

**Error** (404 Not Found):
```json
{
  "error": "schema_not_found",
  "message": "Schema for user-service v2.0.0 not found"
}
```

---

### 2.3 List Schema Versions

**GET** `/internal/schemas/:service`

List all versions for a service.

**Query Parameters**:
- `active_only=true` - Only return active versions
- `limit=10` - Limit results
- `offset=0` - Pagination offset

**Response** (200 OK):
```json
{
  "service_name": "user-service",
  "total": 5,
  "versions": [
    {
      "version": "2.0.0",
      "api_version": "v2",
      "registered_at": "2025-11-20T10:30:00Z",
      "is_active": true
    },
    {
      "version": "1.5.0",
      "api_version": "v1",
      "registered_at": "2025-10-15T08:00:00Z",
      "is_active": true
    }
  ]
}
```

---

### 2.4 Delete Schema

**DELETE** `/internal/schemas/:id`

Soft-delete a schema version.

**Response** (204 No Content)

**Error** (409 Conflict):
```json
{
  "error": "schema_in_use",
  "message": "Cannot delete schema - 3 backends currently using it",
  "backends": ["backend-1", "backend-2", "backend-3"]
}
```

---

## 3. CI/CD Webhook API

### 3.1 Validate Schema

**POST** `/webhooks/schema-validation`

Validate schema changes before deployment.

**Authentication**: API Key in header `X-Webhook-Key`

**Request**:
```json
{
  "service": "user-service",
  "new_version": "2.0.0",
  "previous_version": "1.5.0",
  "openapi_spec": { /* Full OpenAPI spec */ },
  "deployment_id": "deploy-123",
  "triggered_by": "github-actions"
}
```

**Response** (200 OK - Approved):
```json
{
  "approved": true,
  "deployment_id": "deploy-123",
  "changes": [
    {
      "type": "NON_BREAKING",
      "category": "field_added",
      "path": "/components/schemas/User/properties/avatar",
      "message": "Optional field 'avatar' was added"
    }
  ],
  "compatibility_matrix_updated": true,
  "compatible_api_versions": ["v2", "v2.0", "v2.0.0"]
}
```

**Response** (200 OK - Rejected):
```json
{
  "approved": false,
  "deployment_id": "deploy-123",
  "reason": "breaking_changes_detected",
  "changes": [
    {
      "type": "BREAKING",
      "category": "field_removed",
      "path": "/components/schemas/User/properties/phone",
      "severity": "HIGH",
      "message": "Required field 'phone' was removed"
    },
    {
      "type": "BREAKING",
      "category": "type_changed",
      "path": "/components/schemas/User/properties/age",
      "old_value": "string",
      "new_value": "integer",
      "severity": "HIGH",
      "message": "Field type changed from string to integer"
    }
  ],
  "recommendations": [
    "Increment major version to v3.0.0",
    "Or make 'phone' field optional in v2.1.0",
    "Or restore 'phone' field to maintain compatibility"
  ]
}
```

---

## 4. Version Management API

### 4.1 Get Tenant Version Config

**GET** `/admin/tenants/:id/version-config`

Get version configuration for a tenant.

**Response** (200 OK):
```json
{
  "tenant_id": "tenant-123",
  "preferred_api_version": "v2",
  "fallback_api_version": "v1",
  "pinned_backend_version": null,
  "enabled_features": ["pagination", "filtering"],
  "rollout_percentage": 100,
  "migration_status": "COMPLETED",
  "migrated_at": "2025-11-15T14:00:00Z"
}
```

---

### 4.2 Set Tenant Version Config

**POST** `/admin/tenants/:id/version-config`

Set or update tenant version preferences.

**Request**:
```json
{
  "preferred_api_version": "v2",
  "fallback_api_version": "v1",
  "enabled_features": ["pagination", "filtering", "sorting"],
  "rollout_percentage": 50
}
```

**Response** (200 OK):
```json
{
  "tenant_id": "tenant-123",
  "preferred_api_version": "v2",
  "fallback_api_version": "v1",
  "rollout_percentage": 50,
  "updated_at": "2025-11-20T10:45:00Z"
}
```

---

### 4.3 Migrate Tenant Version

**POST** `/admin/tenants/:id/migrate-version`

Initiate tenant migration to new API version.

**Request**:
```json
{
  "target_version": "v2",
  "dry_run": false,
  "force": false
}
```

**Response** (200 OK):
```json
{
  "migration_id": "mig-456",
  "tenant_id": "tenant-123",
  "from_version": "v1",
  "to_version": "v2",
  "status": "IN_PROGRESS",
  "compatibility_check": "PASSED",
  "started_at": "2025-11-20T10:50:00Z"
}
```

**Response** (200 OK - Dry Run):
```json
{
  "dry_run": true,
  "tenant_id": "tenant-123",
  "from_version": "v1",
  "to_version": "v2",
  "compatibility_check": "PASSED",
  "estimated_duration": "30s",
  "potential_issues": []
}
```

**Error** (409 Conflict):
```json
{
  "error": "incompatible_version",
  "message": "No backends support v3 for this tenant's feature set",
  "required_features": ["advanced_filtering"],
  "available_backends": []
}
```

---

### 4.4 Get Version Usage Stats

**GET** `/admin/versions/usage`

Get statistics on API version usage across tenants.

**Query Parameters**:
- `service=user-service` - Filter by service
- `group_by=version` - Group by version or service

**Response** (200 OK):
```json
{
  "total_tenants": 150,
  "versions": [
    {
      "api_version": "v2",
      "tenant_count": 80,
      "percentage": 53.3,
      "backends": 5,
      "last_activity": "2025-11-20T10:00:00Z"
    },
    {
      "api_version": "v1",
      "tenant_count": 70,
      "percentage": 46.7,
      "backends": 3,
      "last_activity": "2025-11-20T09:55:00Z"
    }
  ],
  "deprecation_candidates": [
    {
      "api_version": "v0.9",
      "tenant_count": 0,
      "recommendation": "Safe to deprecate - no active tenants"
    }
  ]
}
```

---

## 5. Policy Management API

### 5.1 Create Policy Version

**POST** `/admin/policies`

Create a new policy version.

**Request**:
```json
{
  "name": "tenant_route",
  "version": "v3.0.0",
  "rego_content": "package tenant_route\n\nallow {\n  input.tenant_tier == \"enterprise\"\n}",
  "author": "admin@example.com",
  "changelog": "Added enterprise tier check"
}
```

**Response** (201 Created):
```json
{
  "id": "policy-789",
  "name": "tenant_route",
  "version": "v3.0.0",
  "is_active": false,
  "is_shadow": false,
  "created_at": "2025-11-20T11:00:00Z"
}
```

---

### 5.2 List Policy Versions

**GET** `/admin/policies`

List all policy versions.

**Query Parameters**:
- `name=tenant_route` - Filter by policy name
- `active_only=true` - Only active policies

**Response** (200 OK):
```json
{
  "policies": [
    {
      "id": "policy-789",
      "name": "tenant_route",
      "version": "v3.0.0",
      "is_active": false,
      "is_shadow": true,
      "evaluation_count": 1250,
      "decision_divergence": 0.8,
      "created_at": "2025-11-20T11:00:00Z"
    },
    {
      "id": "policy-456",
      "name": "tenant_route",
      "version": "v2.1.0",
      "is_active": true,
      "is_shadow": false,
      "evaluation_count": 125000,
      "activated_at": "2025-11-01T10:00:00Z"
    }
  ]
}
```

---

### 5.3 Activate Policy

**PUT** `/admin/policies/:id/activate`

Activate a policy version (becomes current).

**Response** (200 OK):
```json
{
  "id": "policy-789",
  "name": "tenant_route",
  "version": "v3.0.0",
  "is_active": true,
  "activated_at": "2025-11-20T11:15:00Z",
  "previous_version": "v2.1.0"
}
```

---

### 5.4 Enable Shadow Mode

**PUT** `/admin/policies/:id/shadow`

Enable shadow mode for policy testing.

**Request**:
```json
{
  "enable": true
}
```

**Response** (200 OK):
```json
{
  "id": "policy-789",
  "name": "tenant_route",
  "version": "v3.0.0",
  "is_shadow": true,
  "evaluation_count": 0,
  "decision_divergence": 0.0
}
```

---

### 5.5 Compare Policy Versions

**GET** `/admin/policies/:id/diff?compare_with=:other_id`

Compare two policy versions.

**Response** (200 OK):
```json
{
  "policy_a": {
    "id": "policy-456",
    "version": "v2.1.0"
  },
  "policy_b": {
    "id": "policy-789",
    "version": "v3.0.0"
  },
  "diff": {
    "added_rules": ["enterprise_tier_check"],
    "removed_rules": [],
    "modified_rules": ["rate_limit_check"],
    "impact_estimate": "LOW"
  }
}
```

---

### 5.6 Hot-Reload Policy

**POST** `/admin/policies/reload`

Trigger hot-reload from policy files.

**Response** (200 OK):
```json
{
  "reloaded": true,
  "policies_updated": ["tenant_route", "tenant_extension"],
  "timestamp": "2025-11-20T11:20:00Z"
}
```

---

## 6. Admin API

### 6.1 Get Backend Compatibility

**GET** `/admin/backends/:id/compatibility`

Get version compatibility info for a backend.

**Response** (200 OK):
```json
{
  "backend_id": "backend-123",
  "service_version": "2.0.0",
  "api_version": "v2",
  "compatible_api_versions": ["v2", "v2.0", "v2.0.0"],
  "supported_features": ["pagination", "filtering", "sorting"],
  "breaking_changes": ["removed_field_phone"],
  "compatible_tenants": 80,
  "schema_id": "schema-456"
}
```

---

### 6.2 Update Backend Version Info

**PUT** `/admin/backends/:id/version`

Update backend version information.

**Request**:
```json
{
  "service_version": "2.1.0",
  "api_version": "v2",
  "schema_id": "schema-789",
  "compatible_api_versions": ["v2", "v2.0", "v2.1"],
  "supported_features": ["pagination", "filtering", "sorting", "aggregation"]
}
```

**Response** (200 OK):
```json
{
  "backend_id": "backend-123",
  "service_version": "2.1.0",
  "api_version": "v2",
  "updated_at": "2025-11-20T11:30:00Z"
}
```

---

## 7. Authentication

### Internal/Admin APIs
**Method**: Bearer Token (JWT)

**Header**:
```
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
```

**Token Claims**:
```json
{
  "sub": "admin@example.com",
  "role": "admin",
  "permissions": ["schema:write", "policy:write"],
  "exp": 1700000000
}
```

---

### Webhook APIs
**Method**: API Key

**Header**:
```
X-Webhook-Key: sk_live_abc123def456
```

**Verification**:
- Key stored in environment variable
- Constant-time comparison
- Rate limiting: 100 requests/hour

---

## 8. Error Codes

### Standard Error Response
```json
{
  "error": "error_code",
  "message": "Human-readable message",
  "details": { /* Additional context */ },
  "request_id": "req_abc123",
  "timestamp": "2025-11-20T11:40:00Z"
}
```

### Error Codes

| Code | HTTP Status | Description |
|------|-------------|-------------|
| `invalid_schema` | 400 | OpenAPI spec validation failed |
| `schema_not_found` | 404 | Requested schema doesn't exist |
| `schema_in_use` | 409 | Cannot delete active schema |
| `breaking_changes_detected` | 200 | Deployment rejected (in webhook response) |
| `incompatible_version` | 409 | No compatible backends available |
| `invalid_policy` | 400 | Rego compilation failed |
| `policy_not_found` | 404 | Policy version doesn't exist |
| `unauthorized` | 401 | Invalid or missing authentication |
| `forbidden` | 403 | Insufficient permissions |
| `rate_limit_exceeded` | 429 | Too many requests |
| `internal_error` | 500 | Server error |

---

## 9. Rate Limits

| Endpoint Type | Limit | Window |
|---------------|-------|--------|
| Public APIs | 1000 req/min | Per tenant |
| Admin APIs | 100 req/min | Per user |
| Webhook APIs | 100 req/hour | Per API key |
| Internal APIs | Unlimited | - |

**Rate Limit Headers**:
```
X-RateLimit-Limit: 1000
X-RateLimit-Remaining: 950
X-RateLimit-Reset: 1700000000
```

---

## 10. Versioning

### API Versioning Strategy
- **URL-based**: `/api/v2/users`
- **Header-based**: `Accept-Version: v2`
- **Precedence**: URL > Header > Tenant Config > Default (v1)

### Breaking Changes
- Major version increment (v1 → v2)
- Maintain backward compatibility for 1 year
- Deprecation warnings in response headers

**Deprecation Header**:
```
Deprecation: true
Sunset: Wed, 20 Nov 2026 00:00:00 GMT
Link: </api/v2/docs>; rel="successor-version"
```

---

**Document Status**: ✅ **COMPLETE**

**Next**: Database Schema & Migration Guide

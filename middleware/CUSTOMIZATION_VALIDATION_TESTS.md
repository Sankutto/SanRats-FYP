# Customization Validation Test Cases

## Overview
This document describes all test scenarios for customization ID validation in the middleware system.

## Business Logic

### Decision Flow:
```
Request arrives with X-Tenant-ID and optional X-Customization-ID
    ↓
Check if tenant has customizations enabled
    ↓
    ├─ NO customizations configured (Default Tenant):
    │   ├─ X-Customization-ID present? → REJECT (400: CUSTOMIZATION_NOT_SUPPORTED)
    │   └─ X-Customization-ID missing? → ALLOW (proceed to backend)
    │
    └─ HAS customizations configured:
        ├─ X-Customization-ID missing? → REJECT (400: CUSTOMIZATION_ID_REQUIRED)
        └─ X-Customization-ID present?
            ├─ Valid ID? → ALLOW (proceed to backend)
            └─ Invalid ID? → REJECT (401: INVALID_CUSTOMIZATION_ID)
```

## Test Scenarios

### Scenario 1: Default Tenant (No Customizations)
**Tenant:** `default-tenant`  
**Configuration:** `enabled_extensions = []` (empty array)

#### Test Case 1.1: Request WITHOUT Customization ID ✅ SHOULD SUCCEED
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: default-tenant" http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `200 OK`
  - Request proceeds to backend
  - Middleware sets: `is_default_tenant = true`

#### Test Case 1.2: Request WITH Customization ID ❌ SHOULD FAIL
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: default-tenant" \
       -H "X-Customization-ID: CUST-001" \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `400 Bad Request`
  - Error Code: `CUSTOMIZATION_NOT_SUPPORTED`
  - Message: "This tenant does not support customizations"

---

### Scenario 2: Custom Tenant (Has Customizations)
**Tenant:** `custom-tenant`  
**Configuration:** `enabled_extensions = ["api_extensions", "ui_customization"]`  
**Valid Customization IDs:** `CUST-001`, `CUST-002`, `CUST-003`, `CUST-999`

#### Test Case 2.1: Request WITHOUT Customization ID ❌ SHOULD FAIL
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: custom-tenant" http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `400 Bad Request`
  - Error Code: `CUSTOMIZATION_ID_REQUIRED`
  - Message: "Customization ID is required for this tenant"
  - Details: "Please provide X-Customization-ID header"

#### Test Case 2.2: Request WITH VALID Customization ID ✅ SHOULD SUCCEED
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: custom-tenant" \
       -H "X-Customization-ID: CUST-001" \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `200 OK`
  - Request proceeds to backend
  - Middleware sets: `is_default_tenant = false`, `customization_validated = true`

#### Test Case 2.3: Request WITH INVALID Customization ID ❌ SHOULD FAIL
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: custom-tenant" \
       -H "X-Customization-ID: INVALID-999" \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `401 Unauthorized`
  - Error Code: `INVALID_CUSTOMIZATION_ID`
  - Message: "Invalid customization ID for this tenant"

---

### Scenario 3: Multiple Valid Customizations
**Purpose:** Verify all valid customization IDs work correctly

#### Test Case 3.1-3.4: Test Each Valid Customization ID ✅ ALL SHOULD SUCCEED
- **Valid IDs to test:**
  - `CUST-001` (Enterprise Dashboard)
  - `CUST-002` (API Integration Pack)
  - `CUST-003` (Advanced Analytics)
  - `CUST-999` (Beta Features)
- **Expected Result for each:**
  - Status: `200 OK`
  - Request proceeds to backend

---

### Scenario 4: Edge Cases

#### Test Case 4.1: Missing Tenant ID
- **Request:**
  ```bash
  curl http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Handled by `TenantContextMiddleware` (before customization validation)
  - Status: `401 Unauthorized` or `400 Bad Request`

#### Test Case 4.2: Empty Customization ID Header
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: custom-tenant" \
       -H "X-Customization-ID: " \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `400 Bad Request`
  - Error Code: `CUSTOMIZATION_ID_REQUIRED`
  - Empty string treated as missing header

#### Test Case 4.3: Case Sensitivity
- **Request:**
  ```bash
  curl -H "X-Tenant-ID: custom-tenant" \
       -H "X-Customization-ID: cust-001" \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:**
  - Status: `401 Unauthorized`
  - Error Code: `INVALID_CUSTOMIZATION_ID`
  - IDs are case-sensitive: `cust-001` ≠ `CUST-001`

---

### Scenario 5: Different HTTP Methods

#### Test Case 5.1: POST - Default Tenant Without Customization ✅
- **Request:**
  ```bash
  curl -X POST \
       -H "X-Tenant-ID: default-tenant" \
       -H "Content-Type: application/json" \
       -d '{"name":"test"}' \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:** Status `200 OK`

#### Test Case 5.2: POST - Custom Tenant With Valid Customization ✅
- **Request:**
  ```bash
  curl -X POST \
       -H "X-Tenant-ID: custom-tenant" \
       -H "X-Customization-ID: CUST-001" \
       -H "Content-Type: application/json" \
       -d '{"name":"test"}' \
       http://localhost:8080/api/v1/proxy/users
  ```
- **Expected Result:** Status `200 OK`

#### Test Case 5.3: PUT - Custom Tenant Without Customization ❌
- **Request:**
  ```bash
  curl -X PUT \
       -H "X-Tenant-ID: custom-tenant" \
       -H "Content-Type: application/json" \
       -d '{"name":"test"}' \
       http://localhost:8080/api/v1/proxy/users/1
  ```
- **Expected Result:**
  - Status: `400 Bad Request`
  - Error Code: `CUSTOMIZATION_ID_REQUIRED`

---

## Error Response Format

All error responses follow this structure:

```json
{
  "error": "Human-readable error message",
  "code": "ERROR_CODE",
  "details": {
    "tenant_id": "tenant-identifier",
    "customization_id": "provided-customization-id",
    "message": "Additional context"
  }
}
```

### Error Codes:
- `CUSTOMIZATION_NOT_SUPPORTED` - Tenant doesn't support customizations
- `CUSTOMIZATION_ID_REQUIRED` - Tenant requires customization ID but none provided
- `INVALID_CUSTOMIZATION_ID` - Customization ID is not valid for this tenant
- `TENANT_CONFIG_ERROR` - Internal error checking tenant configuration
- `CUSTOMIZATION_VALIDATION_ERROR` - Internal error validating customization

---

## Database Schema

### tenant_configs
Determines if tenant has customizations:
- `enabled_extensions` JSONB - If non-empty array → has customizations

### tenant_customizations
Stores valid customization IDs:
```sql
CREATE TABLE tenant_customizations (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    customization_name VARCHAR(255),
    status VARCHAR(50) DEFAULT 'active',
    UNIQUE(tenant_id, customization_id)
);
```

---

## Middleware Flow

```
1. TenantContextMiddleware
   ↓ (extracts X-Tenant-ID, X-Customization-ID)
   
2. CustomizationValidationMiddleware ⭐ NEW
   ↓ (validates based on tenant configuration)
   
3. PolicyEnforcementMiddleware
   ↓ (evaluates OPA policies)
   
4. RequestTrackingMiddleware
   ↓ (logs request details)
   
5. ProxyHandler
   ↓ (forwards to backend)
```

---

## Running Tests

### Setup Test Data:
```bash
# Run migration to create test tenants
cd middleware
psql -U postgres -d testdb -f scripts/customization_test_setup.sql
```

### Run Test Suite:
```bash
# PowerShell
./test/customization_validation_test.ps1

# Bash (Linux/Mac)
chmod +x test/customization_validation_test.sh
./test/customization_validation_test.sh
```

### Expected Output:
```
╔══════════════════════════════════════════════════════════════╗
║   CUSTOMIZATION VALIDATION TEST SUITE                        ║
╚══════════════════════════════════════════════════════════════╝

TEST 1.1: Default Tenant WITHOUT Customization ID (SHOULD SUCCEED)
✓ PASS: Request without customization ID to default tenant (Status: 200)

TEST 1.2: Default Tenant WITH Customization ID (SHOULD FAIL)
✓ PASS: Request with customization ID to tenant without customizations (Status: 400)
✓ PASS: Error code check (Contains: 'CUSTOMIZATION_NOT_SUPPORTED')

... (more tests) ...

╔══════════════════════════════════════════════════════════════╗
║                      TEST SUMMARY                            ║
╚══════════════════════════════════════════════════════════════╝

Total Tests:  25
Passed:       25
Failed:       0

✓ ALL TESTS PASSED!
```

---

## Test Coverage Summary

| Scenario | Test Cases | Expected Pass |
|----------|------------|---------------|
| Default Tenant | 2 | 2 |
| Custom Tenant | 3 | 3 |
| Multiple Customizations | 4 | 4 |
| Edge Cases | 3 | 3 |
| HTTP Methods | 3 | 3 |
| **TOTAL** | **15** | **15** |

---

## Manual Testing Examples

### Test Default Tenant (No Customization Required):
```bash
# Should SUCCEED
curl -v -H "X-Tenant-ID: default-tenant" http://localhost:8080/api/v1/proxy/users

# Should FAIL
curl -v -H "X-Tenant-ID: default-tenant" \
        -H "X-Customization-ID: CUST-001" \
        http://localhost:8080/api/v1/proxy/users
```

### Test Custom Tenant (Customization Required):
```bash
# Should FAIL
curl -v -H "X-Tenant-ID: custom-tenant" http://localhost:8080/api/v1/proxy/users

# Should SUCCEED
curl -v -H "X-Tenant-ID: custom-tenant" \
        -H "X-Customization-ID: CUST-001" \
        http://localhost:8080/api/v1/proxy/users
```

### Check Observability:
```bash
# View tenant overview with customization stats
curl http://localhost:8080/admin/observability/tenants/custom-tenant

# View request traces
curl http://localhost:8080/admin/observability/tenants/custom-tenant/requests
```

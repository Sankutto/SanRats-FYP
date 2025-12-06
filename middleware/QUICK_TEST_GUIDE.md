# 🚀 Quick Test Guide - Customization Validation

## What Was Built

**New Middleware:** `CustomizationValidationMiddleware`
- Validates if customization IDs are required/valid for each tenant
- Placed after TenantContext, before Policy enforcement
- Returns clear error messages for invalid scenarios

## Test Tenants Created

| Tenant | Configuration | Behavior |
|--------|---------------|----------|
| `default-tenant` | No customizations (`enabled_extensions=[]`) | Works WITHOUT X-Customization-ID header |
| `custom-tenant` | Has customizations (`enabled_extensions=["api_extensions"]`) | REQUIRES X-Customization-ID header |

## Quick Test Commands

### Test 1: Default Tenant (Should Work Without Customization ID)
```powershell
# Should SUCCEED (200 OK)
curl -H "X-Tenant-ID: default-tenant" http://localhost:8080/api/v1/extension-points

# Should FAIL (400 - Customization not supported)
curl -H "X-Tenant-ID: default-tenant" `
     -H "X-Customization-ID: CUST-001" `
     http://localhost:8080/api/v1/extension-points
```

### Test 2: Custom Tenant (Requires Customization ID)
```powershell
# Should FAIL (400 - Customization ID required)
curl -H "X-Tenant-ID: custom-tenant" http://localhost:8080/api/v1/extension-points

# Should SUCCEED (200 OK)
curl -H "X-Tenant-ID: custom-tenant" `
     -H "X-Customization-ID: CUST-001" `
     http://localhost:8080/api/v1/extension-points

# Should FAIL (401 - Invalid customization ID)
curl -H "X-Tenant-ID: custom-tenant" `
     -H "X-Customization-ID: INVALID-999" `
     http://localhost:8080/api/v1/extension-points
```

## Expected Responses

### ✅ Success (Default Tenant, No Customization)
```
Status: 200 OK
{
  "message": "List extension points"
}
```

### ❌ Error: Customization Not Supported
```
Status: 400 Bad Request
{
  "error": "This tenant does not support customizations",
  "code": "CUSTOMIZATION_NOT_SUPPORTED",
  "details": {
    "tenant_id": "default-tenant",
    "customization_id": "CUST-001"
  }
}
```

### ❌ Error: Customization ID Required
```
Status: 400 Bad Request
{
  "error": "Customization ID is required for this tenant",
  "code": "CUSTOMIZATION_ID_REQUIRED",
  "details": {
    "tenant_id": "custom-tenant",
    "message": "Please provide X-Customization-ID header"
  }
}
```

### ❌ Error: Invalid Customization ID
```
Status: 401 Unauthorized
{
  "error": "Invalid customization ID for this tenant",
  "code": "INVALID_CUSTOMIZATION_ID",
  "details": {
    "tenant_id": "custom-tenant",
    "customization_id": "INVALID-999"
  }
}
```

## Run Full Test Suite

```powershell
# Option 1: PowerShell (Windows)
.\test\customization_validation_test.ps1

# Option 2: Bash (Linux/Mac)
chmod +x test/customization_validation_test.sh
./test/customization_validation_test.sh
```

## Check Observability

After running tests, check tracking data:
```powershell
# View tenant overview
curl http://localhost:8080/admin/observability/tenants/default-tenant

# View request traces
curl http://localhost:8080/admin/observability/tenants/custom-tenant/requests
```

## Files to Review

1. **Implementation:** `internal/gateway/customization_validation_middleware.go`
2. **Test Cases:** `CUSTOMIZATION_VALIDATION_TESTS.md`
3. **Summary:** `CUSTOMIZATION_VALIDATION_SUMMARY.md`
4. **Test Scripts:** `test/customization_validation_test.ps1`

## All Test Scenarios

| # | Tenant | Customization ID | Expected | Reason |
|---|--------|------------------|----------|--------|
| 1 | default-tenant | (none) | ✅ 200 | Default tenant, no customization needed |
| 2 | default-tenant | CUST-001 | ❌ 400 | Tenant doesn't support customizations |
| 3 | custom-tenant | (none) | ❌ 400 | Customization ID required |
| 4 | custom-tenant | CUST-001 | ✅ 200 | Valid customization |
| 5 | custom-tenant | INVALID-999 | ❌ 401 | Invalid customization ID |
| 6 | custom-tenant | "" (empty) | ❌ 400 | Treated as missing |
| 7 | custom-tenant | cust-001 (lowercase) | ❌ 401 | Case-sensitive validation |

---

**Status:** ✅ IMPLEMENTED & READY FOR TESTING

All requirements met:
- ✅ Default tenants work without customization ID
- ✅ Custom tenants require customization ID
- ✅ Invalid IDs are rejected with clear errors
- ✅ Full observability integration
- ✅ Comprehensive test suite created

# Complete Setup Guide: Creating Tenant with Policies & Customizations

## 🎯 Overview
This guide walks through the complete flow of:
1. Creating a new tenant
2. Creating policy templates (if needed)
3. Creating customizations for the tenant
4. Binding policies to the tenant
5. Testing the complete setup

---

## 📋 Prerequisites

1. **Start all services:**
   ```powershell
   cd "C:\Users\Thusala\Desktop\Desktop\SLIIT\4th Year 1st Sem\Research\Project"
   docker compose up -d
   ```

2. **Access Admin UI:**
   - URL: http://localhost:5927
   - Dashboard should show existing tenants and statistics

---

## 🏢 STEP 1: Create a New Tenant

### Via Admin UI:

1. **Navigate to Tenants page** (left sidebar → Tenants)

2. **Click "Add Tenant" button** (top right)

3. **Fill in tenant details:**
   ```
   Tenant ID: retail-express
   Tenant Name: Retail Express Ltd
   Tier: Pro
   Status: Active
   Rate Limit: 500 (requests per minute)
   
   Allowed Origins: http://retail.example.com,https://retail.example.com
   Enabled Extensions: ["customization","analytics"]
   ```

4. **Click "Create Tenant"**

### Via API (Alternative):

```bash
POST http://localhost:8080/admin/api/v1/tenants
Content-Type: application/json

{
  "tenant_id": "retail-express",
  "tenant_name": "Retail Express Ltd",
  "tier": "Pro",
  "status": "Active",
  "rate_limit": 500,
  "allowed_origins": ["http://retail.example.com", "https://retail.example.com"],
  "enabled_extensions": ["customization", "analytics"]
}
```

### ✅ Verification:
- Tenant appears in Tenants list
- Status shows as "Active"
- Tier badge displays "Pro"

---

## 📝 STEP 2: Create Policy Templates (If Needed)

**Note:** You already have 7 default templates:
- `rate_limiting`
- `auth_required`
- `role_based_access`
- `data_masking`
- `business_hours`
- `ip_whitelist`
- `data_encryption`

### To Create New Template (Optional):

1. **Navigate to Policy Templates** (left sidebar)

2. **Click "Create Template"**

3. **Fill template details:**
   ```
   Template Name: fraud_detection
   Description: Real-time fraud detection for payment transactions
   
   Category: Security
   
   Default Configuration:
   {
     "risk_threshold": 0.75,
     "check_velocity": true,
     "max_amount": 10000,
     "require_2fa_above": 5000
   }
   
   Template Policy (Rego):
   package tenant.fraud_detection
   
   import data.fraud_scores
   
   default allow = true
   
   deny[msg] {
     input.transaction.amount > 10000
     msg := "Transaction amount exceeds maximum limit"
   }
   
   deny[msg] {
     fraud_scores[input.user.id] > 0.75
     msg := "High fraud risk detected"
   }
   ```

4. **Click "Save Template"**

---

## 🔧 STEP 3: Create Customizations for Tenant

### Via Admin UI:

1. **Navigate to Customizations page** (left sidebar → Tenant Management → Customizations)

2. **Click "Create Customization" button** (top right)

3. **Fill customization details:**
   ```
   Customization ID: RETAIL-001
   Tenant ID: retail-express (select from dropdown)
   Name: Inventory Real-Time Sync
   Description: Real-time inventory synchronization with webhook notifications
   Type: Feature (select from dropdown - auto-loads example config)
   Status: Pending (will need approval)
   Version: 1.0.0
   
   Configuration (JSON):
   {
     "sync_interval_ms": 1000,
     "webhook_url": "https://retail.example.com/webhooks/inventory",
     "retry_attempts": 3,
     "batch_size": 50
   }
   ```
   
   💡 **Tip:** When you select a Type (Feature, Business Logic, Integration, Workflow, Security), an example configuration is auto-loaded into the JSON editor!

4. **Click "Create Customization"**

5. **Create another customization:**
   ```
   Customization ID: RETAIL-002
   Tenant ID: retail-express
   Name: Discount Rules Engine
   Description: Custom discount calculation with promotional rules
   Type: Business Logic (auto-loads example with rules structure)
   Status: Pending
   Version: 1.0.0
   
   Configuration (JSON):
   {
     "discount_rules": [
       {"type": "bulk", "min_quantity": 10, "discount_percent": 15},
       {"type": "seasonal", "months": [11, 12], "discount_percent": 20}
     ],
     "stackable": true,
     "max_discount_percent": 50
   }
   ```

6. **Click "Create Customization"**

### Via API (Alternative):

```bash
POST http://localhost:8080/admin/api/v1/customizations
Content-Type: application/json

{
  "customization_id": "RETAIL-001",
  "tenant_id": "retail-express",
  "name": "Inventory Real-Time Sync",
  "description": "Real-time inventory synchronization",
  "type": "Feature",
  "status": "Pending",
  "config": {
    "sync_interval_ms": 1000,
    "webhook_url": "https://retail.example.com/webhooks/inventory",
    "retry_attempts": 3
  }
}
```

### ✅ Verification:
- Customizations appear in list with status badge (orange "Pending")
- Both RETAIL-001 and RETAIL-002 visible in the table
- Summary cards show updated counts (e.g., "Pending Approval: 2")
- Can use filters to search by ID, name, or tenant
- Can filter by status (All/Pending/Approved/Rejected/Disabled)

---

## ✅ STEP 4: Approve Customizations

### Via Admin UI:

1. **Go to Customizations page** (left sidebar → Tenant Management → Customizations)

2. **Find RETAIL-001 in the list**

3. **Click green "Approve" button** in the Actions column
   - Status badge changes from orange "Pending" to green "Approved"
   - Button changes to "Disable" for future status changes

4. **Repeat for RETAIL-002** - Click "Approve" button

**Alternative Actions Available:**
- **Pending status:** Shows "Approve" (green) and "Reject" (red) buttons
- **Approved status:** Shows "Disable" button
- **Disabled status:** Shows "Enable" button to re-approve
- **All statuses:** Show "Edit" and "Delete" buttons

### Via API (Alternative):

```bash
PATCH http://localhost:8080/admin/api/v1/customizations/RETAIL-001
Content-Type: application/json

{
  "status": "Approved"
}
```

### ✅ Verification:
- Both customizations show green "Approved" status badge with checkmark icon
- Summary cards updated: "Approved" count increased to 2
- Actions column now shows "Disable", "Edit", and "Delete" buttons
- Can click "Edit" to modify configuration or status

---

## 🔗 STEP 5: Bind Policies to Tenant

### Via Admin UI:

1. **Navigate to Policy Bindings page** (or Tenant Policy Bindings)

2. **Click "Create Binding"**

3. **Create first policy binding:**
   ```
   Tenant ID: retail-express
   Policy Template: rate_limiting
   Route Pattern: /api/v1/products/*
   Priority: 100
   Enabled: ✓
   
   Parameters (JSON):
   {
     "requests_per_minute": 500,
     "burst_size": 75,
     "window": "1m"
   }
   
   Customization ID: (leave empty - applies to all)
   ```

4. **Click "Create Binding"**

5. **Create second policy binding:**
   ```
   Tenant ID: retail-express
   Policy Template: auth_required
   Route Pattern: /api/v1/orders/*
   Priority: 110
   Enabled: ✓
   
   Parameters (JSON):
   {
     "token_required": true,
     "require_2fa": false
   }
   
   Customization ID: (leave empty)
   ```

6. **Create customization-specific binding:**
   ```
   Tenant ID: retail-express
   Policy Template: role_based_access
   Route Pattern: /api/v1/inventory/*
   Priority: 120
   Enabled: ✓
   
   Parameters (JSON):
   {
     "allowed_roles": ["inventory_manager", "admin"],
     "require_auth": true
   }
   
   Customization ID: RETAIL-001 (only applies when this customization is used)
   ```

### Via API (Alternative):

```bash
POST http://localhost:8080/admin/api/v1/policy-bindings
Content-Type: application/json

{
  "tenant_id": "retail-express",
  "policy_template_id": "<get from templates table>",
  "route_pattern": "/api/v1/products/*",
  "priority": 100,
  "enabled": true,
  "config": {
    "requests_per_minute": 500,
    "burst_size": 75
  }
}
```

### ✅ Verification:
- 3 policy bindings appear for retail-express
- All show "Enabled" status
- Different priorities (100, 110, 120)

---

## 🧪 STEP 6: Test the Complete Setup

### Test 1: Valid Request WITHOUT Customization

```bash
POST http://localhost:8080/api/v1/products
Headers:
  X-Tenant-ID: retail-express
  Authorization: Bearer <token>
  
Body:
{
  "name": "Laptop",
  "price": 999.99
}

Expected: ✅ 200 OK (rate limit and auth policies applied)
```

### Test 2: Valid Request WITH Customization

```bash
POST http://localhost:8080/api/v1/inventory/sync
Headers:
  X-Tenant-ID: retail-express
  X-Customization-ID: RETAIL-001
  Authorization: Bearer <token>
  X-User-Role: inventory_manager
  
Body:
{
  "products": [
    {"sku": "LAP001", "quantity": 50}
  ]
}

Expected: ✅ 200 OK (all policies applied + RETAIL-001 customization)
```

### Test 3: Invalid Customization ID

```bash
POST http://localhost:8080/api/v1/inventory/sync
Headers:
  X-Tenant-ID: retail-express
  X-Customization-ID: RETAIL-999
  
Expected: ❌ 403 Forbidden
Response: "INVALID_CUSTOMIZATION_ID"
```

### Test 4: Cross-Tenant Customization

```bash
POST http://localhost:8080/api/v1/products
Headers:
  X-Tenant-ID: retail-express
  X-Customization-ID: HEALTH-001  (belongs to healthcare-corp)
  
Expected: ❌ 403 Forbidden
Response: "CUSTOMIZATION_NOT_AUTHORIZED"
```

### Test 5: Disabled Customization

**First, disable RETAIL-002:**
```bash
PATCH http://localhost:8080/admin/api/v1/customizations/RETAIL-002
Body: {"status": "Disabled"}
```

**Then try to use it:**
```bash
POST http://localhost:8080/api/v1/products
Headers:
  X-Tenant-ID: retail-express
  X-Customization-ID: RETAIL-002
  
Expected: ❌ 403 Forbidden
Response: "CUSTOMIZATION_DISABLED"
```

### Test 6: Tier Restriction (Basic tier trying to use customization)

**Create a Basic tier tenant:**
```bash
POST http://localhost:8080/admin/api/v1/tenants
Body: {
  "tenant_id": "basic-tenant",
  "tenant_name": "Basic Shop",
  "tier": "Basic"
}
```

**Create customization for Basic tenant:**
```bash
POST http://localhost:8080/admin/api/v1/customizations
Body: {
  "customization_id": "BASIC-001",
  "tenant_id": "basic-tenant"
}
```

**Try to use customization:**
```bash
POST http://localhost:8080/api/v1/products
Headers:
  X-Tenant-ID: basic-tenant
  X-Customization-ID: BASIC-001
  
Expected: ❌ 403 Forbidden
Response: "CUSTOMIZATION_NOT_SUPPORTED (Basic tier)"
```

---

## 📊 STEP 7: Verify in Dashboard

1. **Go to Dashboard** (http://localhost:5927)

2. **Check Statistics:**
   - Total Tenants: 6 (including retail-express)
   - Total Requests: Updated with test requests
   - Success Rate: Should remain high (~96%)
   - Active Customizations: Increased by 2

3. **Recent Requests:**
   - Should show your test requests
   - Success/failure status
   - Response times

4. **Tenant Details:**
   - Click on "retail-express"
   - See 3 policy bindings
   - See 2 customizations (RETAIL-001 Approved, RETAIL-002 Disabled)
   - See request logs

---

## 🎬 DEMO FLOW for VIVA (3-4 minutes)

### Part 1: Create Everything (1 min)
1. Show Dashboard → Click "Add Tenant"
2. Fill in retail-express details → Create
3. Go to Customizations → Create RETAIL-001 → Create RETAIL-002
4. Approve both customizations
5. Go to Policy Bindings → Create 3 bindings (rate limit, auth, RBAC with RETAIL-001)

### Part 2: Test Valid Flow (30 sec)
1. Open Postman
2. Send valid request WITH customization (RETAIL-001) → ✅ Success
3. Show middleware logs processing the customization

### Part 3: Show Rejection Scenarios (1.5 min)
1. Invalid customization ID (RETAIL-999) → ❌ 403
2. Cross-tenant (use HEALTH-001) → ❌ 403
3. Disabled customization (RETAIL-002) → ❌ 403
4. Basic tier restriction → ❌ 403

### Part 4: Show Observability (30 sec)
1. Go back to Dashboard
2. Show updated request statistics
3. Show recent request logs with success/failure
4. Click into retail-express tenant details

---

## 🎯 Key Points to Mention in VIVA

1. **Tenant Isolation:**
   - Each tenant has separate configuration
   - Customizations are tenant-scoped
   - Cannot use another tenant's customizations

2. **Policy Flexibility:**
   - Policies can be general (all requests) or customization-specific
   - Priority determines evaluation order
   - Can enable/disable without code changes

3. **Approval Workflow:**
   - Customizations require approval before use
   - Status transitions: Pending → Approved → Disabled
   - Enterprise governance built-in

4. **Security & Validation:**
   - Multiple validation layers (tier check, ownership, status, version)
   - Circuit breaker prevents cascade failures
   - Rate limiting per tenant

5. **No-Code Configuration:**
   - Everything done via Admin UI
   - No code deployment needed
   - Real-time policy updates via OPA

---

## 📁 Useful Files for Reference

- **Dashboard Guide:** `DASHBOARD_DEMO_GUIDE.md`
- **Customization Workflow:** `CUSTOMIZATION_WORKFLOW_DEMO.md`
- **Quick Reference:** `CUSTOMIZATION_DEMO_QUICK_REF.md`
- **Postman Collection:** `Customization-Workflow-Demo.postman_collection.json`
- **Demo Scripts:**
  - `setup_demo_dashboard_data_v2.sql` - Tenant & log data
  - `setup_policy_bindings_demo.sql` - Tenant policy bindings
  - `setup_policy_bindings_table.sql` - Policy bindings table

---

## ❓ Common Questions in VIVA

**Q: How do you prevent one tenant from using another's customization?**
A: Middleware validates that customization_id belongs to the requesting tenant_id. If mismatch, returns 403 CUSTOMIZATION_NOT_AUTHORIZED.

**Q: What happens if a customization is disabled while in use?**
A: All requests using that customization_id immediately return 403 CUSTOMIZATION_DISABLED. No caching issues.

**Q: How do policies get generated and deployed?**
A: OPA generates Rego policies from templates + config. Policies are loaded into OPA engine without middleware restart.

**Q: Can customizations override policies?**
A: No, customizations work WITH policies. Policies validate security/business rules regardless of customization.

**Q: What happens during high load?**
A: Circuit breaker kicks in after 5 failures in 10 seconds. Returns 503 to prevent cascade failures. Auto-recovers after cooldown.

---

## 🔄 Cleanup (After Demo)

```sql
-- Remove demo tenant
DELETE FROM policy_bindings WHERE tenant_id = 'retail-express';
DELETE FROM tenant_policy_bindings WHERE tenant_id = 'retail-express';
DELETE FROM customizations WHERE tenant_id = 'retail-express';
DELETE FROM request_logs WHERE tenant_id = 'retail-express';
DELETE FROM tenant_configs WHERE tenant_id = 'retail-express';
```

---

## ✅ Success Checklist

- [ ] Created tenant via Admin UI
- [ ] Created 2 customizations (RETAIL-001, RETAIL-002)
- [ ] Approved both customizations
- [ ] Created 3 policy bindings (rate limit, auth, RBAC)
- [ ] Tested valid request with customization → ✅
- [ ] Tested 4 rejection scenarios → ❌
- [ ] Verified dashboard statistics updated
- [ ] Ready for VIVA demo! 🎉

---

**Good luck with your VIVA presentation! 🚀**

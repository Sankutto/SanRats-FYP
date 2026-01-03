# Complete User Flow Guide: SanRATS Admin UI + Middleware

**A step-by-step guide showing what users do, what the frontend does, and what the middleware does**

---

## 🎯 Overview

This guide walks through the complete policy lifecycle from creation to activation, showing:
- 👤 User actions in the Admin UI
- 🖥️ Frontend operations (React/TypeScript)
- 🔧 Middleware API calls (Go/Gin)
- 💾 Database operations (PostgreSQL)
- 📊 Real-world examples

---

## 📋 Table of Contents

1. [Flow 1: Create a Policy Template](#flow-1-create-a-policy-template)
2. [Flow 2: Bind Template to Tenant](#flow-2-bind-template-to-tenant)
3. [Flow 3: Generate Policy from Binding](#flow-3-generate-policy-from-binding)
4. [Flow 4: Submit Policy for Approval](#flow-4-submit-policy-for-approval)
5. [Flow 5: Approve/Reject Policy](#flow-5-approvereject-policy)
6. [Flow 6: Enable Shadow Mode](#flow-6-enable-shadow-mode)
7. [Flow 7: Monitor Divergence](#flow-7-monitor-divergence)
8. [Flow 8: Gradual Rollout](#flow-8-gradual-rollout)
9. [Flow 9: Full Activation](#flow-9-full-activation)
10. [Complete End-to-End Example](#complete-end-to-end-example)

---

## Flow 1: Create a Policy Template

### 👤 User Actions

1. User opens browser and navigates to `http://localhost:5927`
2. Clicks **Policy Management → Policy Templates**
3. Clicks **Create Template** button
4. Fills in the form:
   - Template Name: "Rate Limit by Tier"
   - Category: "Feature Management"
   - Policy Scope: "Tenant"
   - Description: "Apply rate limits based on tenant tier"
   - Template Content (Rego code):
   ```rego
   package tenant.rate_limit
   
   default allow := false
   
   tier_limits := {
     "free": 100,
     "pro": 1000,
     "enterprise": 10000
   }
   
   allow if {
     input.tenant_id == "{{TENANT_ID}}"
     input.requests_per_minute < tier_limits["{{TIER}}"]
   }
   ```
   - Parameter Schema:
   ```json
   {
     "required": ["TENANT_ID", "TIER"],
     "properties": {
       "TENANT_ID": {"type": "string"},
       "TIER": {"enum": ["free", "pro", "enterprise"]}
     }
   }
   ```
   - Example Parameters:
   ```json
   {
     "TENANT_ID": "acme-corp",
     "TIER": "enterprise"
   }
   ```
   - Tags: ["rate-limiting", "tier-based"]

5. Clicks **Create Template**

### 🖥️ Frontend Operations

**Page:** `PolicyTemplateFormPage.tsx`

```typescript
// When user clicks "Create Template"
const handleSubmit = (values: any) => {
  const templateData = {
    name: values.name,
    category: values.category,
    description: values.description,
    template_content: values.template_content,
    parameter_schema: JSON.parse(values.parameter_schema),
    example_parameters: JSON.parse(values.example_parameters),
    version: "v1.0.0",
    tags: values.tags
  };
  
  // API call
  createMutation.mutate(templateData);
};
```

**API Call:**
```typescript
// services/policyTemplateAPI.ts
POST http://localhost:8080/admin/policy-templates
Headers: {
  "Content-Type": "application/json"
}
Body: {
  "name": "Rate Limit by Tier",
  "category": "FEATURE_MANAGEMENT",
  "description": "Apply rate limits based on tenant tier",
  "template_content": "package tenant.rate_limit...",
  "parameter_schema": {...},
  "example_parameters": {...},
  "version": "v1.0.0",
  "tags": ["rate-limiting", "tier-based"]
}
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_template_handlers.go`

```go
// CreateTemplate handles POST /admin/policy-templates
func (h *PolicyTemplateHandler) CreateTemplate(c *gin.Context) {
    var req CreateTemplateRequest
    if err := c.ShouldBindJSON(&req); err != nil {
        c.JSON(400, gin.H{"error": "invalid_request"})
        return
    }
    
    // Create template record
    template := models.PolicyTemplate{
        ID:               uuid.New().String(),
        Name:             req.Name,
        Category:         req.Category,
        Description:      req.Description,
        TemplateContent:  req.TemplateContent,
        ParameterSchema:  req.ParameterSchema,
        ExampleParameters: req.ExampleParameters,
        Version:          req.Version,
        IsSystemDefined:  false,
        IsActive:         true,
        Tags:             req.Tags,
        CreatedAt:        time.Now(),
        UpdatedAt:        time.Now(),
    }
    
    // Save to database
    if err := h.db.Create(&template).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    h.logger.Info("Policy template created",
        zap.String("template_id", template.ID),
        zap.String("name", template.Name))
    
    c.JSON(201, template)
}
```

### 💾 Database Changes

```sql
-- New row inserted into policy_templates table
INSERT INTO policy_templates (
    id, name, category, description, template_content,
    parameter_schema, example_parameters, version,
    is_system_defined, is_active, tags, created_at, updated_at
) VALUES (
    '1a2b3c4d-...', 'Rate Limit by Tier', 'FEATURE_MANAGEMENT',
    'Apply rate limits based on tenant tier', 'package tenant.rate_limit...',
    '{"required": [...]}', '{"TENANT_ID": "acme-corp", ...}',
    'v1.0.0', false, true, '["rate-limiting", "tier-based"]',
    NOW(), NOW()
);
```

### ✅ Result

- Template appears in **Policy Templates** list
- Can now be used to create bindings
- Status badge shows "Active"
- System shows success message: "Template created successfully"

---

## Flow 2: Bind Template to Tenant

### 👤 User Actions

1. User navigates to **Tenant Management → Policy Bindings**
2. Clicks **Create Binding** button
3. Modal opens, user fills in:
   - Tenant ID: "acme-corp"
   - Policy Template: "Rate Limit by Tier" (selects from dropdown)
   - Customization ID: *(leaves empty for default tenant policy)*
   - Binding Name: "ACME Rate Limit"
   - Priority: 100
   - Parameters:
   ```json
   {
     "TENANT_ID": "acme-corp",
     "TIER": "enterprise"
   }
   ```
4. Clicks **Create**

### 🖥️ Frontend Operations

**Page:** `TenantPolicyBindingsPage.tsx`

```typescript
const handleCreateBinding = (values: any) => {
  const bindingData = {
    tenant_id: values.tenant_id,
    binding: {
      policy_template_id: values.policy_template_id,
      customization_id: values.customization_id || null,
      parameters: JSON.parse(values.parameters),
      binding_name: values.binding_name,
      priority: values.priority || 100,
      auto_regenerate: true,
    }
  };
  
  createBindingMutation.mutate(bindingData);
};
```

**API Call:**
```typescript
POST http://localhost:8080/admin/tenants/acme-corp/policy-bindings
Body: {
  "policy_template_id": "1a2b3c4d-...",
  "customization_id": null,
  "parameters": {
    "TENANT_ID": "acme-corp",
    "TIER": "enterprise"
  },
  "binding_name": "ACME Rate Limit",
  "priority": 100,
  "auto_regenerate": true
}
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_template_handlers.go`

```go
func (h *PolicyTemplateHandler) CreateTenantBinding(c *gin.Context) {
    tenantID := c.Param("tenant_id")
    
    var req CreateBindingRequest
    c.ShouldBindJSON(&req)
    
    // Verify template exists
    var template models.PolicyTemplate
    if err := h.db.First(&template, "id = ?", req.PolicyTemplateID).Error; err != nil {
        c.JSON(404, gin.H{"error": "template_not_found"})
        return
    }
    
    // Create binding
    binding := models.TenantPolicyBinding{
        ID:                uuid.New().String(),
        TenantID:          tenantID,
        PolicyTemplateID:  req.PolicyTemplateID,
        CustomizationID:   req.CustomizationID,
        Parameters:        req.Parameters,
        BindingName:       req.BindingName,
        Priority:          req.Priority,
        IsActive:          true,
        AutoRegenerate:    req.AutoRegenerate,
        IsDefault:         req.CustomizationID == nil || *req.CustomizationID == "",
        GenerationStatus:  "PENDING",
        CreatedAt:         time.Now(),
        UpdatedAt:         time.Now(),
    }
    
    if err := h.db.Create(&binding).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // Preload relationships for response
    h.db.Preload("PolicyTemplate").First(&binding, "id = ?", binding.ID)
    
    h.logger.Info("Policy binding created",
        zap.String("binding_id", binding.ID),
        zap.String("tenant_id", tenantID))
    
    c.JSON(201, binding)
}
```

### 💾 Database Changes

```sql
-- New row in tenant_policy_bindings table
INSERT INTO tenant_policy_bindings (
    id, tenant_id, policy_template_id, customization_id,
    parameters, binding_name, priority, is_active,
    auto_regenerate, is_default, generation_status,
    created_at, updated_at
) VALUES (
    '5e6f7g8h-...', 'acme-corp', '1a2b3c4d-...', NULL,
    '{"TENANT_ID": "acme-corp", "TIER": "enterprise"}',
    'ACME Rate Limit', 100, true, true, true, 'PENDING',
    NOW(), NOW()
);
```

### ✅ Result

- Binding appears in **Policy Bindings** list
- Status shows **PENDING** (not generated yet)
- Blue badge shows "Default" (no customization ID)
- Priority: 100 displayed
- Ready to generate policy

---

## Flow 2.5: Edit Policy Binding

### 👤 User Actions

1. User navigates to **Tenant Management → Policy Bindings**
2. Finds the binding they want to edit in the table
3. Clicks the **Edit** icon (pencil) next to the binding
4. Modal opens with pre-filled form showing current values:
   - Tenant ID: "acme-corp" *(read-only)*
   - Policy Template: "Rate Limit by Tier" *(current selection)*
   - Customization ID: *(current value or empty)*
   - Binding Name: "ACME Rate Limit"
   - Priority: 100
   - Parameters:
   ```json
   {
     "TENANT_ID": "acme-corp",
     "TIER": "enterprise"
   }
   ```
5. User modifies the parameters:
   ```json
   {
     "TENANT_ID": "acme-corp",
     "TIER": "pro"
   }
   ```
6. Changes priority from 100 to 150
7. Clicks **Save**

### 🖥️ Frontend Operations

**Page:** `TenantPolicyBindingsPage.tsx`

```typescript
// When user clicks Edit button
const handleEditClick = (record: TenantPolicyBinding) => {
  setEditingBinding(record);
  form.setFieldsValue({
    tenant_id: record.tenant_id,
    policy_template_id: record.policy_template_id,
    customization_id: record.customization_id,
    binding_name: record.binding_name,
    priority: record.priority,
    parameters: JSON.stringify(record.parameters, null, 2),
    auto_regenerate: record.auto_regenerate,
  });
  setIsModalVisible(true);
};

// When user clicks Save
const updateBindingMutation = useMutation({
  mutationFn: ({ id, data }: { id: string; data: UpdateBindingRequest }) =>
    tenantPolicyBindingAPI.update(id, data),
  onSuccess: () => {
    message.success("Binding updated successfully");
    queryClient.invalidateQueries({ queryKey: ["tenant-policy-bindings"] });
    setIsModalVisible(false);
    setEditingBinding(null);
    form.resetFields();
  },
  onError: () => {
    message.error("Failed to update binding");
  }
});

const handleUpdateBinding = (values: any) => {
  if (!editingBinding) return;
  
  const updateData: UpdateBindingRequest = {
    parameters: JSON.parse(values.parameters),
    binding_name: values.binding_name,
    priority: values.priority,
    auto_regenerate: values.auto_regenerate,
    is_active: true,
  };
  
  updateBindingMutation.mutate({
    id: editingBinding.id,
    data: updateData
  });
};
```

**API Call:**
```typescript
// services/policyTemplateAPI.ts
PUT http://localhost:8080/admin/policy-bindings/5e6f7g8h-...
Headers: {
  "Content-Type": "application/json"
}
Body: {
  "parameters": {
    "TENANT_ID": "acme-corp",
    "TIER": "pro"
  },
  "binding_name": "ACME Rate Limit",
  "priority": 150,
  "auto_regenerate": true,
  "is_active": true
}
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_template_handlers.go`

```go
// UpdateTenantBinding handles PUT /admin/policy-bindings/:id
func (h *PolicyTemplateHandler) UpdateTenantBinding(c *gin.Context) {
    bindingID := c.Param("id")
    
    // Load existing binding
    var binding models.TenantPolicyBinding
    if err := h.db.First(&binding, "id = ?", bindingID).Error; err != nil {
        if err == gorm.ErrRecordNotFound {
            c.JSON(404, gin.H{
                "error": "not_found",
                "message": "Binding not found",
            })
            return
        }
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // Parse update request
    var req struct {
        Parameters     map[string]interface{} `json:"parameters"`
        BindingName    string                 `json:"binding_name"`
        Priority       *int                   `json:"priority"`
        AutoRegenerate *bool                  `json:"auto_regenerate"`
        IsActive       *bool                  `json:"is_active"`
    }
    
    if err := c.ShouldBindJSON(&req); err != nil {
        c.JSON(400, gin.H{
            "error": "invalid_request",
            "message": err.Error(),
        })
        return
    }
    
    userEmail := c.GetString("user_email")
    parametersChanged := false
    
    // Update fields if provided
    if req.Parameters != nil {
        binding.Parameters = req.Parameters
        parametersChanged = true
    }
    if req.BindingName != "" {
        binding.BindingName = req.BindingName
    }
    if req.Priority != nil {
        binding.Priority = *req.Priority
    }
    if req.AutoRegenerate != nil {
        binding.AutoRegenerate = *req.AutoRegenerate
    }
    if req.IsActive != nil {
        binding.IsActive = *req.IsActive
    }
    
    binding.UpdatedAt = time.Now()
    
    // Save changes
    if err := h.db.Save(&binding).Error; err != nil {
        c.JSON(500, gin.H{
            "error": "database_error",
            "message": "Failed to update binding",
        })
        return
    }
    
    // Auto-regenerate if parameters changed and auto_regenerate is true
    if parametersChanged && binding.AutoRegenerate {
        binding.GenerationStatus = "PENDING"
        h.db.Save(&binding)
        
        // Trigger async regeneration
        go func(bindingID string) {
            _, err := h.generator.GenerateFromBinding(bindingID, userEmail)
            if err != nil {
                h.logger.Error("Auto-regeneration failed",
                    zap.String("binding_id", bindingID),
                    zap.Error(err))
            }
        }(binding.ID)
        
        h.logger.Info("Binding updated, triggering auto-regeneration",
            zap.String("binding_id", bindingID))
    } else {
        h.logger.Info("Binding updated",
            zap.String("binding_id", bindingID))
    }
    
    // Preload relationships for response
    h.db.Preload("PolicyTemplate").First(&binding, "id = ?", binding.ID)
    
    c.JSON(200, binding)
}
```

### 💾 Database Changes

```sql
-- Update tenant_policy_bindings
UPDATE tenant_policy_bindings
SET 
    parameters = '{"TENANT_ID": "acme-corp", "TIER": "pro"}'::jsonb,
    priority = 150,
    generation_status = CASE 
        WHEN auto_regenerate = true THEN 'PENDING'
        ELSE generation_status
    END,
    updated_at = NOW()
WHERE id = '5e6f7g8h-...';

-- If auto_regenerate is true, a new policy will be generated
-- This creates/updates a row in policy_versions (see Flow 3)
```

### 🔄 Auto-Regeneration Flow

**If `auto_regenerate` is enabled and parameters changed:**

1. Binding status set to **PENDING**
2. Background job triggers `GenerateFromBinding()`
3. New policy version created with updated parameters
4. Old policy version remains in database (versioning)
5. Binding status updates to **GENERATED**
6. `generated_policy_id` updated to new policy

**Benefits:**
- ✅ No manual regeneration needed
- ✅ Parameters stay in sync with policy
- ✅ Version history maintained
- ✅ Instant feedback in UI

### ✅ Result

**Immediate Changes:**
- Binding priority updated: 100 → 150
- Parameters updated in database
- `updated_at` timestamp refreshed

**If Auto-Regenerate Enabled:**
- Status briefly shows **PENDING** with spinner
- After ~2 seconds, status changes to **GENERATED**
- Green success message: "Binding updated and policy regenerated"
- New policy version appears in **Generated Policies** page
- Old policy remains for rollback if needed

**If Auto-Regenerate Disabled:**
- Success message: "Binding updated successfully"
- Status remains as previous state
- User must manually click **Generate** to update policy
- Warning indicator shows "Parameters changed - regeneration needed"

### 📊 Use Cases

**Use Case 1: Change Tenant Tier**
```
Before: {"TENANT_ID": "acme-corp", "TIER": "pro"}
After:  {"TENANT_ID": "acme-corp", "TIER": "enterprise"}
Result: Rate limit increases from 1000 to 10000 requests/min
```

**Use Case 2: Update Allowed Routes**
```
Before: {"ROUTES": ["/api/read/*"]}
After:  {"ROUTES": ["/api/read/*", "/api/write/*"]}
Result: Tenant gains write access to APIs
```

**Use Case 3: Adjust Priority**
```
Scenario: Two bindings conflict
Solution: Increase priority of preferred binding
Result: Higher priority binding evaluated first
```

### ⚠️ Important Notes

1. **Tenant ID Cannot Change** - Binding is tied to specific tenant
2. **Policy Template Cannot Change** - Must create new binding
3. **Generated Policy Versioned** - Old versions preserved
4. **Active Policies Unaffected** - Changes only affect new generations
5. **Validation Required** - Parameters must match template schema

---

## Flow 3: Generate Policy from Binding

### 👤 User Actions

1. User views the binding in **Policy Bindings** page
2. Sees status: **PENDING** with yellow tag
3. Clicks **Generate** button next to the binding

### 🖥️ Frontend Operations

**Page:** `TenantPolicyBindingsPage.tsx`

```typescript
const generatePolicyMutation = useMutation({
  mutationFn: (bindingId: string) =>
    tenantPolicyBindingAPI.generatePolicy(bindingId),
  onSuccess: () => {
    message.success("Policy generated successfully");
    queryClient.invalidateQueries({ queryKey: ["tenant-policy-bindings"] });
  }
});

// When user clicks Generate
<Button 
  icon={<PlayCircleOutlined />}
  onClick={() => generatePolicyMutation.mutate(binding.id)}
>
  Generate
</Button>
```

**API Call:**
```typescript
POST http://localhost:8080/admin/policy-bindings/5e6f7g8h-.../generate
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_template_handlers.go`

```go
func (h *PolicyTemplateHandler) GeneratePolicy(c *gin.Context) {
    bindingID := c.Param("id")
    
    // Load binding with template
    var binding models.TenantPolicyBinding
    if err := h.db.Preload("PolicyTemplate").First(&binding, "id = ?", bindingID).Error; err != nil {
        c.JSON(404, gin.H{"error": "binding_not_found"})
        return
    }
    
    // Generate policy using template
    regoContent, err := h.generator.GenerateFromTemplate(
        binding.PolicyTemplate.TemplateContent,
        binding.Parameters,
    )
    if err != nil {
        binding.GenerationStatus = "FAILED"
        binding.GenerationError = err.Error()
        h.db.Save(&binding)
        c.JSON(500, gin.H{"error": "generation_failed", "details": err.Error()})
        return
    }
    
    // Create policy version
    policy := models.PolicyVersion{
        ID:              uuid.New().String(),
        Name:            fmt.Sprintf("%s_%s_policy", binding.TenantID, binding.BindingName),
        Version:         "v1.0.0",
        RegoContent:     regoContent,
        Author:          "system",
        Changelog:       fmt.Sprintf("Generated from template: %s", binding.PolicyTemplate.Name),
        ApprovalStatus:  "draft",
        IsActive:        false,
        IsShadow:        false,
        RolloutPercentage: 0,
        CreatedAt:       time.Now(),
        UpdatedAt:       time.Now(),
    }
    
    if err := h.db.Create(&policy).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // Update binding
    binding.GeneratedPolicyID = &policy.ID
    binding.GenerationStatus = "GENERATED"
    binding.LastGeneratedAt = pq.NullTime{Time: time.Now(), Valid: true}
    binding.GenerationError = ""
    h.db.Save(&binding)
    
    h.logger.Info("Policy generated from binding",
        zap.String("policy_id", policy.ID),
        zap.String("binding_id", bindingID))
    
    c.JSON(200, gin.H{
        "status": "success",
        "policy_id": policy.ID,
        "binding_id": bindingID,
        "message": "Policy generated successfully",
    })
}
```

**Policy Generator:** `internal/policy/generator.go`

```go
func (g *PolicyGenerator) GenerateFromTemplate(template string, params map[string]interface{}) (string, error) {
    result := template
    
    // Replace all {{PARAM}} placeholders
    for key, value := range params {
        placeholder := fmt.Sprintf("{{%s}}", key)
        
        var replacement string
        switch v := value.(type) {
        case string:
            replacement = fmt.Sprintf("\"%s\"", v)
        case []interface{}:
            jsonBytes, _ := json.Marshal(v)
            replacement = string(jsonBytes)
        default:
            jsonBytes, _ := json.Marshal(v)
            replacement = string(jsonBytes)
        }
        
        result = strings.ReplaceAll(result, placeholder, replacement)
    }
    
    // Validate generated Rego
    if err := g.validateRego(result); err != nil {
        return "", fmt.Errorf("invalid rego: %w", err)
    }
    
    return result, nil
}
```

### 💾 Database Changes

```sql
-- New policy_versions row
INSERT INTO policy_versions (
    id, name, version, rego_content, author, changelog,
    approval_status, is_active, is_shadow, rollout_percentage,
    created_at, updated_at
) VALUES (
    '9i0j1k2l-...', 'acme-corp_ACME Rate Limit_policy', 'v1.0.0',
    'package tenant.rate_limit
     default allow := false
     tier_limits := {"free": 100, "pro": 1000, "enterprise": 10000}
     allow if {
       input.tenant_id == "acme-corp"
       input.requests_per_minute < tier_limits["enterprise"]
     }',
    'system', 'Generated from template: Rate Limit by Tier',
    'draft', false, false, 0, NOW(), NOW()
);

-- Update tenant_policy_bindings
UPDATE tenant_policy_bindings
SET 
    generated_policy_id = '9i0j1k2l-...',
    generation_status = 'GENERATED',
    last_generated_at = NOW(),
    generation_error = '',
    updated_at = NOW()
WHERE id = '5e6f7g8h-...';
```

### ✅ Result

- Binding status changes to **GENERATED** (green tag)
- Policy created in DRAFT state
- Generated Rego stored in database
- Policy appears in **Generated Policies** page
- Ready for submission and approval

---

## Flow 4: Submit Policy for Approval

### 👤 User Actions

1. User navigates to **Policy Management → Approval Workflow**
2. Sees the policy in **Draft** tab
3. Clicks **View Details** to review the policy
4. Modal opens showing:
   - Policy name
   - Version
   - Author
   - Generated Rego content
5. Clicks **Submit** button

### 🖥️ Frontend Operations

**Page:** `PolicyApprovalPage.tsx`

```typescript
const submitMutation = useMutation({
  mutationFn: (id: string) => policyAPI.submit(id),
  onSuccess: () => {
    message.success("Policy submitted for approval");
    queryClient.invalidateQueries({ queryKey: ["policies"] });
  }
});

// When user clicks Submit
<Button 
  type="primary"
  icon={<SendOutlined />}
  onClick={() => submitMutation.mutate(policy.id)}
>
  Submit
</Button>
```

**API Call:**
```typescript
POST http://localhost:8080/admin/policies/9i0j1k2l-.../submit
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_approval_handlers.go`

```go
func (h *PolicyApprovalHandler) SubmitPolicyForApproval(c *gin.Context) {
    policyID := c.Param("id")
    
    var policy models.PolicyVersion
    if err := h.db.First(&policy, "id = ?", policyID).Error; err != nil {
        c.JSON(404, gin.H{"error": "policy_not_found"})
        return
    }
    
    // Validate can submit
    if policy.ApprovalStatus != "draft" {
        c.JSON(400, gin.H{"error": "invalid_state", 
            "message": "Only draft policies can be submitted"})
        return
    }
    
    // Update status
    policy.ApprovalStatus = "pending"
    policy.UpdatedAt = time.Now()
    
    if err := h.db.Save(&policy).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // TODO: Send notification to admins
    // h.notifier.NotifyAdmins("New policy pending approval", policy)
    
    h.logger.Info("Policy submitted for approval",
        zap.String("policy_id", policyID),
        zap.String("policy_name", policy.Name))
    
    c.JSON(200, policy)
}
```

### 💾 Database Changes

```sql
UPDATE policy_versions
SET 
    approval_status = 'pending',
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';
```

### ✅ Result

- Policy moves from **Draft** tab to **Pending Approval** tab
- Status badge changes to yellow "PENDING"
- Admins can now review and approve/reject
- Audit log entry created

---

## Flow 5: Approve/Reject Policy

### 👤 Admin Actions (Approve)

1. Admin navigates to **Policy Management → Approval Workflow**
2. Clicks on **Pending Approval** tab
3. Sees the submitted policy
4. Clicks **Review** button
5. Modal opens with full policy details
6. Reviews the Rego content
7. Clicks **Approve** button

### 🖥️ Frontend Operations

**Page:** `PolicyApprovalPage.tsx`

```typescript
const approveMutation = useMutation({
  mutationFn: (id: string) => policyAPI.approve(id),
  onSuccess: () => {
    message.success("Policy approved successfully");
    queryClient.invalidateQueries({ queryKey: ["policies"] });
    setIsReviewModalVisible(false);
  }
});

// Approval Modal
<Modal 
  title={`Review Policy: ${selectedPolicy?.name}`}
  footer={[
    <Button 
      key="reject"
      danger
      onClick={() => /* show rejection reason input */}
    >
      Reject
    </Button>,
    <Button 
      key="approve"
      type="primary"
      onClick={() => approveMutation.mutate(selectedPolicy.id)}
    >
      Approve
    </Button>
  ]}
>
  {/* Policy details display */}
</Modal>
```

**API Call:**
```typescript
PUT http://localhost:8080/admin/policies/9i0j1k2l-.../approve
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_approval_handlers.go`

```go
func (h *PolicyApprovalHandler) ApprovePolicy(c *gin.Context) {
    policyID := c.Param("id")
    adminID := c.GetString("user_id") // From JWT
    
    var policy models.PolicyVersion
    if err := h.db.First(&policy, "id = ?", policyID).Error; err != nil {
        c.JSON(404, gin.H{"error": "policy_not_found"})
        return
    }
    
    // Validate can approve
    if policy.ApprovalStatus != "pending" {
        c.JSON(400, gin.H{"error": "invalid_state"})
        return
    }
    
    // Update policy
    now := time.Now()
    policy.ApprovalStatus = "approved"
    policy.ApprovedBy = &adminID
    policy.ApprovedAt = pq.NullTime{Time: now, Valid: true}
    policy.RolloutPercentage = 0 // Start at 0% (shadow mode ready)
    policy.UpdatedAt = now
    
    if err := h.db.Save(&policy).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // Audit log
    audit := models.AuditLog{
        ID:        uuid.New().String(),
        UserID:    adminID,
        Action:    "APPROVE_POLICY",
        Resource:  "policy_version",
        ResourceID: policyID,
        Details:   fmt.Sprintf("Approved policy: %s", policy.Name),
        Timestamp: now,
    }
    h.db.Create(&audit)
    
    // TODO: Notify policy creator
    
    h.logger.Info("Policy approved",
        zap.String("policy_id", policyID),
        zap.String("approved_by", adminID))
    
    c.JSON(200, policy)
}
```

### 💾 Database Changes

```sql
-- Update policy
UPDATE policy_versions
SET 
    approval_status = 'approved',
    approved_by = 'admin-user-id',
    approved_at = NOW(),
    rollout_percentage = 0,
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';

-- Create audit log
INSERT INTO audit_logs (
    id, user_id, action, resource, resource_id, details, timestamp
) VALUES (
    'audit-123-...', 'admin-user-id', 'APPROVE_POLICY',
    'policy_version', '9i0j1k2l-...', 
    'Approved policy: acme-corp_ACME Rate Limit_policy', NOW()
);
```

### ✅ Result

- Policy moves to **Approved** tab
- Status badge changes to green "APPROVED"
- Rollout percentage set to 0%
- Ready for shadow mode testing
- Policy creator notified

---

## Flow 6: Enable Shadow Mode

### 👤 User Actions

1. User navigates to **Policy Management → Generated Policies**
2. Finds the approved policy
3. Clicks on the policy row to view details modal
4. Toggles **Shadow Mode** switch to ON

### 🖥️ Frontend Operations

**Page:** `GeneratedPoliciesPage.tsx`

```typescript
const shadowModeMutation = useMutation({
  mutationFn: ({ id, enable }: { id: string; enable: boolean }) =>
    policyAPI.enableShadow(id, enable),
  onSuccess: (_, variables) => {
    message.success(
      `Shadow mode ${variables.enable ? 'enabled' : 'disabled'} successfully`
    );
    queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
  }
});

// Detail Modal
<Switch
  checked={selectedPolicy.is_shadow}
  onChange={(checked) =>
    shadowModeMutation.mutate({
      id: selectedPolicy.id,
      enable: checked
    })
  }
/>
```

**API Call:**
```typescript
PUT http://localhost:8080/admin/policies/9i0j1k2l-.../shadow
Body: {
  "enable": true
}
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_handlers.go`

```go
func (h *PolicyHandler) EnableShadowMode(c *gin.Context) {
    policyID := c.Param("id")
    
    var req struct {
        Enable bool `json:"enable"`
    }
    c.ShouldBindJSON(&req)
    
    var policy models.PolicyVersion
    if err := h.db.First(&policy, "id = ?", policyID).Error; err != nil {
        c.JSON(404, gin.H{"error": "policy_not_found"})
        return
    }
    
    // Validate policy is approved
    if policy.ApprovalStatus != "approved" {
        c.JSON(400, gin.H{"error": "policy_not_approved"})
        return
    }
    
    // Update shadow mode
    policy.IsShadow = req.Enable
    policy.UpdatedAt = time.Now()
    
    if err := h.db.Save(&policy).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // Load policy into OPA for shadow evaluation
    if req.Enable {
        if err := h.opaClient.LoadShadowPolicy(policy.ID, policy.RegoContent); err != nil {
            h.logger.Error("Failed to load shadow policy to OPA", 
                zap.Error(err))
            // Continue anyway - will be retried
        }
    } else {
        h.opaClient.UnloadShadowPolicy(policy.ID)
    }
    
    h.logger.Info("Shadow mode updated",
        zap.String("policy_id", policyID),
        zap.Bool("enabled", req.Enable))
    
    c.JSON(200, policy)
}
```

### 💾 Database Changes

```sql
UPDATE policy_versions
SET 
    is_shadow = true,
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';
```

### 🔄 Runtime Changes

**OPA Engine:**
- Shadow policy loaded into OPA with namespace `shadow.{policy_id}`
- During request processing:
  - Active policy evaluates normally
  - Shadow policy evaluates in parallel (non-blocking)
  - Results compared and divergence tracked
  - Only active policy decision is used

### ✅ Result

- Policy shows **SHADOW** badge (purple)
- Rollout percentage remains 0%
- Policy evaluation begins in parallel
- Divergence metrics start accumulating
- No impact on actual request decisions

---

## Flow 7: Monitor Divergence

### 👤 User Actions

1. User navigates to **Policy Management → Shadow Monitoring**
2. Sees dashboard with:
   - Total shadow policies: 1
   - Total evaluations: 1,247
   - Average divergence rate: 0.3%
   - High-risk policies: 0
3. Views detailed table showing the policy
4. Checks divergence rate and recommendation

### 🖥️ Frontend Operations

**Page:** `PolicyDivergenceDashboard.tsx`

```typescript
const { data: policies } = useQuery({
  queryKey: ['policies-divergence'],
  queryFn: () => policyAPI.list(),
});

const shadowPolicies = policies?.filter(p => p.is_shadow) || [];
const totalEvaluations = shadowPolicies.reduce(
  (sum, p) => sum + p.evaluation_count, 0
);
const avgDivergence = shadowPolicies.length > 0
  ? shadowPolicies.reduce((sum, p) => sum + p.decision_divergence, 0) / shadowPolicies.length
  : 0;

// Display metrics
<Statistic
  title="Active Shadow Policies"
  value={shadowPolicies.length}
/>
<Statistic
  title="Total Evaluations"
  value={totalEvaluations}
/>
<Statistic
  title="Avg Divergence Rate"
  value={(avgDivergence * 100).toFixed(2)}
  suffix="%"
/>
```

### 🔧 Middleware Operations

**Request Processing:** `internal/gateway/policy_middleware.go`

```go
func (m *PolicyMiddleware) EvaluatePolicy(c *gin.Context) {
    tenantID := c.GetString("tenant_id")
    
    // Get active policy
    var activePolicy models.PolicyVersion
    m.db.Where("is_active = ? AND tenant_id = ?", true, tenantID).
        First(&activePolicy)
    
    // Evaluate active policy
    input := map[string]interface{}{
        "tenant_id": tenantID,
        "path": c.Request.URL.Path,
        "method": c.Request.Method,
        "requests_per_minute": m.getRateLimit(tenantID),
    }
    
    activeResult, err := m.opaClient.Evaluate("tenant.rate_limit.allow", input)
    
    // Get shadow policies
    var shadowPolicies []models.PolicyVersion
    m.db.Where("is_shadow = ? AND tenant_id = ?", true, tenantID).
        Find(&shadowPolicies)
    
    // Evaluate shadow policies in parallel (non-blocking)
    for _, shadowPolicy := range shadowPolicies {
        go func(policy models.PolicyVersion) {
            shadowResult, err := m.opaClient.Evaluate(
                fmt.Sprintf("shadow.%s.allow", policy.ID),
                input,
            )
            
            // Compare results
            diverged := (activeResult != shadowResult)
            
            // Update metrics
            m.db.Model(&policy).Updates(map[string]interface{}{
                "evaluation_count": gorm.Expr("evaluation_count + 1"),
                "decision_divergence": gorm.Expr(
                    "CASE WHEN ? THEN (decision_divergence * evaluation_count + 1) / (evaluation_count + 1) ELSE decision_divergence * evaluation_count / (evaluation_count + 1) END",
                    diverged,
                ),
            })
            
            if diverged {
                // Log divergence details
                m.logger.Warn("Shadow policy divergence detected",
                    zap.String("policy_id", policy.ID),
                    zap.Bool("active_result", activeResult),
                    zap.Bool("shadow_result", shadowResult),
                    zap.Any("input", input))
            }
        }(shadowPolicy)
    }
    
    // Use active policy decision
    if !activeResult {
        c.JSON(403, gin.H{"error": "policy_denied"})
        c.Abort()
        return
    }
    
    c.Next()
}
```

### 💾 Database Changes

```sql
-- After each evaluation (running average calculation)
UPDATE policy_versions
SET 
    evaluation_count = evaluation_count + 1,
    decision_divergence = CASE 
        WHEN [results_differ] THEN 
            (decision_divergence * evaluation_count + 1) / (evaluation_count + 1)
        ELSE 
            decision_divergence * evaluation_count / (evaluation_count + 1)
    END
WHERE id = '9i0j1k2l-...';

-- After 1000 evaluations, might look like:
-- evaluation_count: 1247
-- decision_divergence: 0.003 (0.3% divergence)
```

### ✅ Result

- Dashboard shows real-time metrics
- Divergence rate: 0.3% (LOW RISK - Green)
- Recommendation: "SAFE - Ready for Rollout"
- Over 1000 evaluations collected
- No high-risk issues detected

---

## Flow 8: Gradual Rollout

### 👤 User Actions

1. User navigates to **Policy Management → Generated Policies**
2. Finds the policy with low divergence
3. Clicks **Manage Rollout** button
4. Slider appears showing current: 0% (Shadow)
5. User moves slider to **10%**
6. Clicks **Update Rollout**
7. Waits and monitors for 1 day
8. Sees no issues, increases to **50%**
9. Monitors for another day
10. Finally sets to **100%**

### 🖥️ Frontend Operations

**Page:** `GeneratedPoliciesPage.tsx`

```typescript
const [rolloutPercentage, setRolloutPercentage] = useState(0);

const rolloutMutation = useMutation({
  mutationFn: ({ id, percentage }: { id: string; percentage: number }) =>
    policyAPI.updateRollout(id, percentage),
  onSuccess: () => {
    message.success("Rollout percentage updated successfully");
    queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
    setIsRolloutModalVisible(false);
  }
});

// Rollout Modal
<Modal title="Manage Rollout Percentage">
  <Slider
    min={0}
    max={100}
    step={10}
    value={rolloutPercentage}
    onChange={setRolloutPercentage}
    marks={{
      0: '0% (Shadow)',
      10: '10%',
      50: '50%',
      100: '100% (Full)'
    }}
  />
  <Button onClick={() => rolloutMutation.mutate({
    id: selectedPolicy.id,
    percentage: rolloutPercentage
  })}>
    Update Rollout
  </Button>
</Modal>
```

**API Call:**
```typescript
PATCH http://localhost:8080/admin/policies/9i0j1k2l-.../rollout
Body: {
  "percentage": 10  // or 50, or 100
}
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_handlers.go`

```go
func (h *PolicyHandler) UpdateRolloutPercentage(c *gin.Context) {
    policyID := c.Param("id")
    
    var req struct {
        Percentage int `json:"percentage" binding:"min=0,max=100"`
    }
    c.ShouldBindJSON(&req)
    
    var policy models.PolicyVersion
    if err := h.db.First(&policy, "id = ?", policyID).Error; err != nil {
        c.JSON(404, gin.H{"error": "policy_not_found"})
        return
    }
    
    // Validate policy is approved
    if policy.ApprovalStatus != "approved" {
        c.JSON(400, gin.H{"error": "policy_not_approved"})
        return
    }
    
    // Update rollout percentage
    policy.RolloutPercentage = req.Percentage
    policy.UpdatedAt = time.Now()
    
    if err := h.db.Save(&policy).Error; err != nil {
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    h.logger.Info("Rollout percentage updated",
        zap.String("policy_id", policyID),
        zap.Int("percentage", req.Percentage))
    
    c.JSON(200, policy)
}
```

**Request Routing:** `internal/gateway/policy_selector.go`

```go
func (s *PolicySelector) SelectPolicyForRequest(tenantID string, requestID string) *models.PolicyVersion {
    // Get all approved policies for tenant
    var policies []models.PolicyVersion
    s.db.Where("approval_status = ? AND tenant_id = ?", "approved", tenantID).
        Order("created_at DESC").
        Find(&policies)
    
    if len(policies) == 0 {
        return nil
    }
    
    // Find active policy
    var activePolicy *models.PolicyVersion
    for i := range policies {
        if policies[i].IsActive {
            activePolicy = &policies[i]
            break
        }
    }
    
    // Find rollout policies
    var rolloutPolicies []models.PolicyVersion
    for i := range policies {
        if policies[i].RolloutPercentage > 0 && 
           policies[i].RolloutPercentage < 100 &&
           !policies[i].IsActive {
            rolloutPolicies = append(rolloutPolicies, policies[i])
        }
    }
    
    // Determine which policy to use based on rollout
    for _, rolloutPolicy := range rolloutPolicies {
        // Hash request ID for consistent routing
        hash := s.hashRequest(requestID)
        threshold := float64(rolloutPolicy.RolloutPercentage) / 100.0
        
        if hash < threshold {
            // This request uses the rollout policy
            return &rolloutPolicy
        }
    }
    
    // Use active policy
    return activePolicy
}

func (s *PolicySelector) hashRequest(requestID string) float64 {
    h := fnv.New64a()
    h.Write([]byte(requestID))
    return float64(h.Sum64()) / float64(math.MaxUint64)
}
```

### 💾 Database Changes

```sql
-- At 10% rollout
UPDATE policy_versions
SET 
    rollout_percentage = 10,
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';

-- At 50% rollout
UPDATE policy_versions
SET 
    rollout_percentage = 50,
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';

-- At 100% rollout
UPDATE policy_versions
SET 
    rollout_percentage = 100,
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';
```

### ✅ Result

- **10% Rollout:** 10% of requests use new policy, 90% use old
- **50% Rollout:** 50/50 split
- **100% Rollout:** All requests use new policy
- Progress bar shows current percentage
- Consistent request routing (same request ID → same policy)
- Monitor for errors/performance issues at each stage

---

## Flow 9: Full Activation

### 👤 User Actions

1. User sees policy at **100% rollout** with no issues
2. Navigates to **Generated Policies** page
3. Clicks **Activate Policy** button
4. Confirmation dialog appears
5. User clicks **Confirm**

### 🖥️ Frontend Operations

**Page:** `GeneratedPoliciesPage.tsx`

```typescript
const activateMutation = useMutation({
  mutationFn: (id: string) => policyAPI.activate(id),
  onSuccess: () => {
    message.success("Policy activated successfully");
    queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
  }
});

// Activate button with confirmation
<Popconfirm
  title="Activate this policy?"
  description="This will make the policy active in production."
  onConfirm={() => activateMutation.mutate(policy.id)}
>
  <Button type="primary" icon={<PlayCircleOutlined />}>
    Activate Policy
  </Button>
</Popconfirm>
```

**API Call:**
```typescript
PUT http://localhost:8080/admin/policies/9i0j1k2l-.../activate
```

### 🔧 Middleware Operations

**Handler:** `internal/gateway/policy_handlers.go`

```go
func (h *PolicyHandler) ActivatePolicy(c *gin.Context) {
    policyID := c.Param("id")
    
    var policy models.PolicyVersion
    if err := h.db.First(&policy, "id = ?", policyID).Error; err != nil {
        c.JSON(404, gin.H{"error": "policy_not_found"})
        return
    }
    
    // Validate can activate
    if policy.ApprovalStatus != "approved" {
        c.JSON(400, gin.H{"error": "policy_not_approved"})
        return
    }
    
    if policy.RolloutPercentage != 100 {
        c.JSON(400, gin.H{"error": "rollout_not_complete",
            "message": "Policy must be at 100% rollout before activation"})
        return
    }
    
    // Begin transaction
    tx := h.db.Begin()
    
    // Deactivate existing active policies for this tenant
    if err := tx.Model(&models.PolicyVersion{}).
        Where("tenant_id = ? AND is_active = ?", policy.TenantID, true).
        Update("is_active", false).Error; err != nil {
        tx.Rollback()
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    // Activate new policy
    now := time.Now()
    policy.IsActive = true
    policy.ActivatedAt = pq.NullTime{Time: now, Valid: true}
    policy.IsShadow = false  // Remove shadow mode
    policy.UpdatedAt = now
    
    if err := tx.Save(&policy).Error; err != nil {
        tx.Rollback()
        c.JSON(500, gin.H{"error": "database_error"})
        return
    }
    
    tx.Commit()
    
    // Write policy to file system
    policyFile := fmt.Sprintf("./policies/%s-v%s.rego", 
        policy.Name, policy.Version)
    if err := os.WriteFile(policyFile, []byte(policy.RegoContent), 0644); err != nil {
        h.logger.Error("Failed to write policy file", zap.Error(err))
    }
    
    // Reload OPA policies
    if err := h.opaClient.ReloadPolicies(); err != nil {
        h.logger.Error("Failed to reload OPA policies", zap.Error(err))
    }
    
    h.logger.Info("Policy activated",
        zap.String("policy_id", policyID),
        zap.String("policy_name", policy.Name))
    
    c.JSON(200, policy)
}
```

### 💾 Database Changes

```sql
-- Deactivate old policy
UPDATE policy_versions
SET is_active = false
WHERE tenant_id = 'acme-corp' AND is_active = true;

-- Activate new policy
UPDATE policy_versions
SET 
    is_active = true,
    activated_at = NOW(),
    is_shadow = false,
    updated_at = NOW()
WHERE id = '9i0j1k2l-...';
```

### 📁 File System Changes

```bash
# New policy file written
./policies/acme-corp_ACME_Rate_Limit_policy-vv1.0.0.rego
```

### 🔄 OPA Reload

```bash
# OPA reloads all policies from ./policies/
curl -X POST http://localhost:8181/v1/policies
```

### ✅ Result

- Policy shows **ACTIVE** badge (green)
- Old policy deactivated
- New policy handling all traffic
- Shadow mode disabled
- Policy file persisted
- OPA serving new policy
- **Complete lifecycle successful!**

---

## Complete End-to-End Example

### Scenario: ACME Corp Needs Rate Limiting

**Timeline:** 5 days from creation to activation

#### Day 1: Create and Bind

**9:00 AM** - Policy Manager creates template
- Creates "Rate Limit by Tier" template
- Template saved to database

**9:15 AM** - Bind to ACME tenant
- Binds template to acme-corp tenant
- Parameters: TIER=enterprise, limit=10000 requests/min
- Binding status: PENDING

**9:20 AM** - Generate policy
- Clicks "Generate" button
- System generates Rego policy
- Policy created in DRAFT state
- Status: GENERATED

#### Day 2: Submit and Approve

**10:00 AM** - Submit for approval
- Policy Manager submits policy
- Status changes to PENDING
- Admin team notified

**2:00 PM** - Admin reviews
- Admin opens approval workflow
- Reviews generated Rego code
- Verifies parameters correct
- Clicks "Approve"
- Status: APPROVED, Rollout: 0%

#### Day 3: Shadow Mode Testing

**9:00 AM** - Enable shadow mode
- Admin enables shadow mode
- Policy loaded into OPA for parallel evaluation
- Begin collecting metrics

**Throughout Day** - Monitor divergence
- 5,000 evaluations completed
- Divergence rate: 0.2% (very low)
- No critical issues detected
- Recommendation: Safe to proceed

#### Day 4: Gradual Rollout

**9:00 AM** - Start 10% rollout
- Admin sets rollout to 10%
- 10% of traffic uses new policy
- Monitor for 8 hours

**5:00 PM** - Increase to 50%
- No issues at 10%
- Increase to 50% rollout
- Monitor continues

#### Day 5: Full Activation

**10:00 AM** - Complete rollout
- Still no issues at 50%
- Set rollout to 100%
- All traffic using new policy

**2:00 PM** - Full activation
- Policy stable at 100%
- Admin clicks "Activate"
- Old policy deactivated
- New policy fully active
- ✅ **Mission Complete!**

### Metrics Summary

- **Total Evaluations:** 15,000+
- **Divergence Rate:** 0.2%
- **Errors:** 0
- **Downtime:** 0 seconds
- **Rollback Required:** No
- **Success Rate:** 100%

---

## API Endpoints Reference

### Policy Templates

| Method | Endpoint | Purpose |
|--------|----------|---------|
| GET | `/admin/policy-templates` | List all templates |
| GET | `/admin/policy-templates/:id` | Get template details |
| POST | `/admin/policy-templates` | Create new template |
| PUT | `/admin/policy-templates/:id` | Update template |
| DELETE | `/admin/policy-templates/:id` | Delete template |

### Policy Bindings

| Method | Endpoint | Purpose |
|--------|----------|---------|
| GET | `/admin/policy-bindings` | List all bindings |
| GET | `/admin/tenants/:id/policy-bindings` | List tenant bindings |
| POST | `/admin/tenants/:id/policy-bindings` | Create binding |
| PUT | `/admin/policy-bindings/:id` | Update binding |
| DELETE | `/admin/policy-bindings/:id` | Delete binding |
| POST | `/admin/policy-bindings/:id/generate` | Generate policy |

### Policy Lifecycle

| Method | Endpoint | Purpose |
|--------|----------|---------|
| GET | `/admin/policies` | List all policies |
| GET | `/admin/policies/:id` | Get policy details |
| POST | `/admin/policies/:id/submit` | Submit for approval |
| PUT | `/admin/policies/:id/approve` | Approve policy |
| PUT | `/admin/policies/:id/reject` | Reject policy |
| PUT | `/admin/policies/:id/shadow` | Enable/disable shadow |
| PATCH | `/admin/policies/:id/rollout` | Update rollout % |
| PUT | `/admin/policies/:id/activate` | Activate policy |
| PUT | `/admin/policies/:id/deactivate` | Deactivate policy |

---

## Database Tables Summary

### policy_templates
- Reusable policy templates with parameters
- Can be system-defined or custom

### tenant_policy_bindings
- Links templates to tenants
- Contains parameter values
- Tracks generation status

### policy_versions
- Generated policies from bindings
- Tracks approval status
- Manages rollout and activation

### audit_logs
- Records all admin actions
- Tracks who did what when
- Compliance and debugging

---

## Key Takeaways

1. **No-Code Interface:** Users never write Rego manually
2. **Template Reuse:** Create once, use for multiple tenants
3. **Safe Deployment:** Shadow mode → Gradual rollout → Activation
4. **Full Audit Trail:** Every action logged
5. **Zero Downtime:** Gradual rollout prevents disruption
6. **Data-Driven:** Divergence metrics guide decisions
7. **Role-Based:** Policy Managers create, Admins approve
8. **Reversible:** Can deactivate and rollback if needed

---

**This completes the full user flow guide for the SanRATS Admin UI and Middleware integration!**

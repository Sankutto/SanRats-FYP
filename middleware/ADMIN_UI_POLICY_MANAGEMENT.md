# Admin Portal UI - Policy Management with Customization Support

## Overview

Updated the SanRATS Admin Portal to support the new **customization-based policy mapping system**. The UI now allows administrators to manage policy templates, create tenant-specific and customization-specific policy bindings, and auto-generate policies.

---

## 🎨 UI Components Created

### 1. **Navigation Menu** (App.tsx)

**Updated Structure:**
```
├─ Dashboard
├─ Policy Management
│  ├─ Generated Policies
│  ├─ Policy Templates
│  └─ Create Template
└─ Tenant Management
   ├─ Tenant Configurations
   └─ Policy Bindings
```

**Features:**
- Grouped menu items for better organization
- Icons for visual clarity
- Nested submenus for related functionality

---

### 2. **Policy Template List Page** (`PolicyTemplateListPage.tsx`)

**Purpose:** Browse and manage reusable policy templates

**Features:**
- ✅ Filter by category (Security, Access Control, Feature Management, Breaking Changes)
- ✅ Search by name or description
- ✅ View system-defined vs custom templates
- ✅ Duplicate templates for quick customization
- ✅ Edit/Delete templates (except system templates)
- ✅ Usage statistics card

**UI Elements:**
| Column | Description |
|--------|-------------|
| Template Name | Name + System badge if system-defined |
| Category | Color-coded tag |
| Description | Truncated with ellipsis |
| Version | Template version |
| Tags | Custom tags for categorization |
| Status | Active/Inactive |
| Actions | View, Edit, Duplicate, Delete |

---

### 3. **Policy Template Form Page** (`PolicyTemplateFormPage.tsx`)

**Purpose:** Create or edit policy templates

**Features:**
- ✅ Load from predefined templates (7 pre-built templates)
- ✅ Template name, category, description fields
- ✅ **Policy Scope selector**: Tenant (default) | Customization | Both
- ✅ Rego template content with syntax highlighting
- ✅ Parameter schema editor (JSON format)
- ✅ Example parameters for documentation
- ✅ Tag management for categorization

**Form Fields:**
```tsx
- Template Name (required)
- Version (default: v1.0.0)
- Category (dropdown: Security, Access Control, etc.)
- Policy Scope (NEW: TENANT | CUSTOMIZATION | BOTH)
- Description (textarea)
- Template Content (Rego code with placeholders)
- Parameter Schema (JSON)
- Example Parameters (JSON)
- Tags (multi-select)
```

**Predefined Template Loader:**
- Dropdown showing all 7 predefined templates
- One-click load with all fields pre-filled
- Easy customization starting point

---

### 4. **Tenant Policy Bindings Page** (`TenantPolicyBindingsPage.tsx`)

**Purpose:** Manage policy bindings for tenants and customizations

**Features:**
- ✅ **Three-tab view**:
  - All Bindings
  - Default Policies (customization_id = NULL)
  - Customization Policies (customization_id set)
- ✅ Filter by tenant
- ✅ Create new bindings with modal form
- ✅ Generate policies from bindings
- ✅ Regenerate stale policies
- ✅ Priority management
- ✅ Status tracking (PENDING, GENERATED, FAILED)

**Table Columns:**
| Column | Description |
|--------|-------------|
| Tenant ID | Which tenant owns this binding |
| Template | Linked policy template with category tag |
| **Scope** | **Default** (blue) or **Customization** (purple) + ID |
| Binding Name | Optional friendly name |
| Priority | Higher = evaluated first |
| Status | PENDING, GENERATED, FAILED, NEEDS_REGENERATION |
| Active | YES/NO |
| Actions | Generate, Regenerate, Edit, Delete |

**Create Binding Modal:**
```tsx
- Tenant ID (input)
- Policy Template (dropdown with category tags)
- Customization ID (optional - leave empty for default)
- Binding Name (optional)
- Priority (number, default 100)
- Parameters (JSON editor)
```

---

## 🔧 Key UI/UX Features

### Visual Indicators

**Scope Badges:**
- 🔵 **Default** - Blue tag for tenant-level policies
- 🟣 **Customization** - Purple tag with customization ID

**Category Colors:**
- 🔴 **Security** - Red
- 🟠 **Access Control** - Orange
- 🟢 **Feature Management** - Green
- 🟣 **Breaking Changes** - Purple

**Status Indicators:**
- ⏳ **PENDING** - Processing tag
- ✅ **GENERATED** - Success tag
- ❌ **FAILED** - Error tag
- ⚠️ **NEEDS_REGENERATION** - Warning tag

### User Workflows

#### Creating a Customization-Specific Policy

1. Navigate to **Tenant Management → Policy Bindings**
2. Click **Create Binding**
3. Fill in modal:
   ```
   Tenant ID: acme-corp
   Template: Tier-Based Access Control
   Customization ID: C123  ← KEY FIELD
   Priority: 150
   Parameters: {"TIER": "premium", "FEATURES": ["analytics"]}
   ```
4. Click **Create** → Status: PENDING
5. Click **Generate** → System creates Rego policy
6. Status changes to **GENERATED** ✅

#### Creating Default Tenant Policy

Same as above, but **leave Customization ID empty**

---

## 📊 Dashboard Integration

The UI provides clear visibility into:
- Total templates available
- Active vs inactive templates
- System vs custom templates
- Total bindings per tenant
- Generation success/failure rates
- Default vs customization policy counts

---

## 🎯 Developer Experience Improvements

### Before (Old System)
```
❌ No template reusability
❌ Manual policy creation for each tenant
❌ No customization support
❌ Difficult to track which policies apply
```

### After (New System)
```
✅ 7 predefined templates ready to use
✅ One template → Many tenant bindings
✅ Customization-specific policies
✅ Visual indicators for scope
✅ Auto-generation from templates
✅ Three-tab filtering (All/Default/Customization)
```

---

## 🚀 Integration Points

### API Endpoints Used

**Policy Templates:**
- `GET /admin/policy-templates` - List templates
- `POST /admin/policy-templates` - Create template
- `PUT /admin/policy-templates/:id` - Update template
- `DELETE /admin/policy-templates/:id` - Delete template

**Tenant Policy Bindings:**
- `GET /admin/policy-bindings` - List all bindings
- `GET /admin/tenants/:id/policy-bindings` - List tenant bindings
- `POST /admin/tenants/:id/policy-bindings` - Create binding
- `PUT /admin/policy-bindings/:id` - Update binding
- `DELETE /admin/policy-bindings/:id` - Delete binding
- `POST /admin/policy-bindings/:id/generate` - Generate policy

---

## 📝 Files Created/Modified

### New Files
1. `src/pages/PolicyTemplateListPage.tsx` - Template browsing
2. `src/pages/PolicyTemplateFormPage.tsx` - Template creation/editing
3. `src/pages/TenantPolicyBindingsPage.tsx` - Binding management

### Modified Files
1. `src/App.tsx` - Updated navigation menu and routes
2. `src/services/policyTemplateAPI.ts` - Added `listAll()` method and updated function signatures

---

## 💡 Usage Examples

### Example 1: Admin Creates Template
1. Go to **Policy Management → Create Template**
2. Select "Tier-Based Access" from predefined dropdown
3. Customize description and parameters
4. Save template

### Example 2: Bind Template to Tenant (Default)
1. Go to **Tenant Management → Policy Bindings**
2. Create new binding:
   - Tenant: `acme-corp`
   - Template: `Tier-Based Access`
   - Customization ID: *(leave empty)*
   - Parameters: `{"TIER": "enterprise"}`
3. Generate policy → Applied to all requests from `acme-corp`

### Example 3: Bind Template to Customization
1. Same as above, but set:
   - Customization ID: `C123`
2. Generate policy → Only applied when request has `X-Customization-ID: C123`

---

## 🎨 UI Screenshots (Conceptual)

### Policy Bindings Page - Tabs
```
┌─────────────────────────────────────────────────┐
│ [All] [Default ●] [Customization ●]            │
├─────────────────────────────────────────────────┤
│ Tenant    │ Template    │ Scope          │ ... │
├──────────┼─────────────┼───────────────┼─────│
│ acme     │ Tier Access │ ● Default     │ ✓   │
│ acme     │ IP Filter   │ ● C123        │ ⏳  │
│ beta     │ Rate Limit  │ ● Default     │ ✓   │
└─────────────────────────────────────────────────┘
```

### Create Binding Modal
```
┌──────────────────────────────────────┐
│ Create Policy Binding                │
├──────────────────────────────────────┤
│ Tenant ID: [acme-corp____________]   │
│ Template:  [▾ Tier-Based Access  ]   │
│ Customization ID: [C123_________]    │
│           (leave empty for default)  │
│ Priority:  [150_________________]    │
│ Parameters: {                        │
│   "TIER": "premium",                 │
│   "FEATURES": ["analytics"]          │
│ }                                    │
│                                      │
│ [Create] [Cancel]                    │
└──────────────────────────────────────┘
```

---

## ✅ Testing Checklist

- [ ] Navigate to all new pages without errors
- [ ] Load predefined template in form
- [ ] Create new policy template
- [ ] Create default tenant binding
- [ ] Create customization-specific binding
- [ ] Generate policy from binding
- [ ] Filter bindings by tab (All/Default/Customization)
- [ ] Search and filter templates
- [ ] Duplicate existing template
- [ ] View generation status updates

---

## 🔮 Future Enhancements

1. **Visual Policy Editor** - Drag-and-drop policy builder
2. **Policy Preview** - Show generated Rego before saving
3. **Bulk Operations** - Generate multiple policies at once
4. **Policy Testing UI** - Test policies with sample requests
5. **Customization Picker** - Dropdown of existing customizations
6. **Validation** - Real-time parameter schema validation
7. **Diff Viewer** - Compare policy versions side-by-side

---

## 📚 Documentation Links

- [Backend Implementation](./CUSTOMIZATION_POLICY_MAPPING.md)
- [Policy Templates](./src/data/policyTemplates.ts)
- [API Reference](./POLICY_REUSABILITY_IMPLEMENTATION.md)

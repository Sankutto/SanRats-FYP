# SanRATS Admin UI - User Flow Implementation

## Overview

The SanRATS Admin UI has been fully updated to support the complete policy lifecycle management workflow as defined in the middleware. This includes policy creation, approval workflow, shadow mode testing, gradual rollout, and divergence monitoring.

---

## 🎯 Complete User Flows Implemented

### 1. **Policy Creation Flow**

**Pages:** Policy Templates → Create/Edit Template

**User Journey:**
1. Admin navigates to **Policy Management → Policy Templates**
2. Can browse existing templates or create new ones
3. Template creation supports:
   - Pre-defined templates (7 built-in options)
   - Custom Rego policy templates
   - Parameter schemas for dynamic policy generation
   - Policy scope selection (Tenant/Customization/Both)

**Key Features:**
- ✅ No-code policy builder with form-based creation
- ✅ Rego template with placeholders for customization
- ✅ Parameter schema validation
- ✅ Category-based organization (Security, Access Control, Feature Management, Breaking Changes)
- ✅ System vs custom template distinction

---

### 2. **Policy Binding and Generation Flow**

**Pages:** Tenant Management → Policy Bindings

**User Journey:**
1. Navigate to **Tenant Management → Policy Bindings**
2. View existing bindings in three tabs:
   - **All**: All policy bindings
   - **Default**: Tenant-level policies (no customization ID)
   - **Customization**: Customization-specific policies
3. Create new binding by selecting:
   - Tenant ID
   - Policy template
   - Customization ID (optional - leave empty for default)
   - Parameters (JSON)
   - Priority
4. Generate policy from binding
5. System auto-generates Rego policy based on template + parameters

**Key Features:**
- ✅ Visual scope indicators (Default vs Customization badges)
- ✅ Priority management for policy evaluation order
- ✅ Auto-regeneration when template changes
- ✅ Status tracking (PENDING, GENERATED, FAILED, NEEDS_REGENERATION)
- ✅ Three-tab filtering for easy navigation

---

### 3. **Policy Approval Workflow** ⭐ NEW

**Pages:** Policy Management → Approval Workflow

**User Journey:**

#### **Step 1: Draft → Submit**
1. Policy Manager creates a policy (draft status)
2. Reviews policy content
3. Clicks "Submit for Approval"
4. Status changes to **PENDING**
5. Admin team is notified

#### **Step 2: Admin Review**
1. Admin navigates to **Policy Management → Approval Workflow**
2. Views **Pending Approval** tab
3. Clicks "Review" on a policy
4. Reviews:
   - Policy name, version, author
   - Rego policy content
   - Changelog
5. Decision:
   - **Approve**: Sets status to APPROVED, enables rollout
   - **Reject**: Sets status to REJECTED, requires reason

#### **Step 3: Post-Approval**
- Approved policies appear in **Approved** tab
- Ready for shadow mode testing and gradual rollout
- Rejected policies appear in **Rejected** tab with reason

**Key Features:**
- ✅ Four-tab workflow (Draft, Pending, Approved, Rejected)
- ✅ Inline policy review modal
- ✅ Rejection reason tracking
- ✅ Audit trail of approver and timestamps
- ✅ Approval status badges with color coding

---

### 4. **Shadow Mode Testing & Gradual Rollout** ⭐ NEW

**Pages:** Policy Management → Generated Policies

**User Journey:**

#### **Stage 1: Shadow Mode (0% Rollout)**
1. Navigate to **Policy Management → Generated Policies**
2. Find approved policy
3. Enable **Shadow Mode** toggle
4. Policy is evaluated in parallel but doesn't affect decisions
5. System tracks divergence between shadow and active policy

#### **Stage 2: Monitor Divergence**
1. Navigate to **Policy Management → Shadow Monitoring**
2. View divergence metrics:
   - Total evaluations
   - Divergence rate (% of different decisions)
   - Recommendations (Safe, Monitor, Review Required)

#### **Stage 3: Gradual Rollout**
1. Return to **Generated Policies**
2. Click **Manage Rollout** on approved policy
3. Use slider to set rollout percentage:
   - **0%**: Shadow mode only
   - **10%**: Canary deployment (10% of traffic)
   - **50%**: Half rollout
   - **100%**: Full deployment
4. System applies policy to selected percentage of requests

#### **Stage 4: Full Activation**
1. When rollout = 100% and divergence is low
2. Click **Activate Policy**
3. Policy becomes fully active
4. Previous version is deactivated

**Key Features:**
- ✅ Shadow mode toggle for safe testing
- ✅ Rollout percentage slider (0%, 10%, 50%, 100%)
- ✅ Visual progress bars for rollout status
- ✅ Evaluation count tracking
- ✅ Divergence rate monitoring
- ✅ One-click activation/deactivation
- ✅ Real-time status updates

---

### 5. **Shadow Mode Divergence Monitoring** ⭐ NEW

**Pages:** Policy Management → Shadow Monitoring

**User Journey:**
1. View dashboard with key metrics:
   - Active shadow policies count
   - Total evaluations across all shadow policies
   - Average divergence rate
   - High-risk policies (>10% divergence)
2. Review detailed table:
   - Per-policy divergence rates
   - Evaluation counts
   - Visual progress indicators
   - Risk-based recommendations
3. Identify policies ready for rollout vs those needing review

**Risk Levels:**
- 🟢 **Low Risk (<1%)**: Safe for rollout
- 🟡 **Medium Risk (1-10%)**: Monitor closely
- 🔴 **High Risk (>10%)**: Review required

**Key Features:**
- ✅ Real-time divergence statistics
- ✅ Color-coded risk indicators
- ✅ Automated recommendations
- ✅ Educational content explaining divergence
- ✅ Alert for high-risk policies
- ✅ Evaluation count tracking

---

## 📊 Navigation Structure

```
SanRATS Admin
├─ Dashboard
│
├─ Policy Management ⭐ UPDATED
│  ├─ Generated Policies (NEW - Policy lifecycle management)
│  ├─ Approval Workflow (NEW - Submit/Approve/Reject flow)
│  ├─ Policy Templates (Existing - Create reusable templates)
│  └─ Shadow Monitoring (NEW - Divergence dashboard)
│
├─ Tenant Management
│  ├─ Tenants (Existing - Tenant configuration)
│  └─ Policy Bindings (Existing - Bind templates to tenants)
│
└─ Monitoring
   └─ Observability (Existing - Tenant metrics)
```

---

## 🔄 Complete Workflow Example

### Scenario: Adding Rate Limiting Policy for Premium Tier

#### **Week 1: Policy Creation**
1. Admin creates "Rate Limit by Tier" template
2. Sets parameters: `{"TIER": "premium", "RATE_LIMIT": 1000}`
3. Saves template

#### **Week 2: Binding & Generation**
1. Admin binds template to tenant "acme-corp"
2. Sets customization ID = `C123` (premium customization)
3. Clicks "Generate" → System creates Rego policy
4. Policy status: **DRAFT**

#### **Week 3: Approval**
1. Policy Manager submits policy for approval
2. Status: **PENDING**
3. Admin reviews policy in **Approval Workflow**
4. Admin approves → Status: **APPROVED**

#### **Week 4: Shadow Mode**
1. Admin enables shadow mode in **Generated Policies**
2. Rollout = 0% (shadow only)
3. System evaluates policy for 3 days
4. Collects 5,000 evaluations
5. Divergence rate: 0.5% (low risk)

#### **Week 5: Gradual Rollout**
1. Admin increases rollout to 10%
2. Monitors for 2 days → No issues
3. Increases to 50%
4. Monitors for 2 more days → Stable
5. Sets rollout to 100%

#### **Week 6: Full Activation**
1. Admin clicks "Activate"
2. Policy is now fully active
3. All requests for "acme-corp" with `X-Customization-ID: C123` are rate-limited

---

## 🎨 UI Components Added

### New Pages
1. **GeneratedPoliciesPage.tsx** - Policy lifecycle management
2. **PolicyApprovalPage.tsx** - Approval workflow
3. **PolicyDivergenceDashboard.tsx** - Shadow mode monitoring

### Updated Pages
- **App.tsx** - Enhanced navigation with nested menus
- **index.html** - Updated title

### API Service
- **policyAPI.ts** - Complete lifecycle methods:
  - `submit()` - Submit for approval
  - `approve()` - Approve policy
  - `reject()` - Reject with reason
  - `activate()` - Activate policy
  - `deactivate()` - Deactivate policy
  - `enableShadow()` - Toggle shadow mode
  - `updateRollout()` - Set rollout percentage

---

## 🔧 Key Features by Page

### Generated Policies Page
- ✅ Filter by status (Active, Shadow, Approved)
- ✅ View policy details modal
- ✅ Enable/disable shadow mode
- ✅ Manage rollout percentage with slider
- ✅ Activate/deactivate policies
- ✅ Evaluation count badges
- ✅ Divergence rate tags

### Approval Workflow Page
- ✅ Four-tab layout (Draft, Pending, Approved, Rejected)
- ✅ Submit draft policies for approval
- ✅ Review policy content in modal
- ✅ Approve/reject actions
- ✅ Rejection reason text area
- ✅ Approval history tracking
- ✅ Status badges

### Shadow Monitoring Dashboard
- ✅ Key metrics cards (Active policies, Evaluations, Avg divergence, High-risk count)
- ✅ High-risk policy alerts
- ✅ Detailed divergence table
- ✅ Risk-based recommendations
- ✅ Progress bars for divergence rates
- ✅ Educational content

---

## 🚀 Alignment with Middleware User Flows

The frontend now perfectly aligns with the middleware flows documented in:
- `NO_CODE_POLICY_FLOW.md` - Approval workflow sequences
- `POLICY_MANAGEMENT_UI.md` - Admin UI architecture
- `ADMIN_UI_POLICY_MANAGEMENT.md` - Policy binding workflows

### Key Alignment Points:

| Middleware Flow | Frontend Implementation |
|----------------|-------------------------|
| Policy Creation | Policy Templates + Builder |
| Submit for Approval | Approval Workflow page with Submit button |
| Admin Review | Review modal with Approve/Reject actions |
| Shadow Mode | Generated Policies page with Shadow toggle |
| Rollout Management | Rollout slider (0%, 10%, 50%, 100%) |
| Divergence Tracking | Shadow Monitoring dashboard |
| Activation | Activate button with confirmations |

---

## 📱 User Experience Highlights

### Visual Indicators
- 🔵 **Default** badge - Tenant-level policies
- 🟣 **Customization** badge - Customization-specific policies
- 🟢 **ACTIVE** - Policy is running
- 🟣 **SHADOW** - Policy in testing mode
- 🔴 **High Risk** - Divergence > 10%
- 🟡 **Medium Risk** - Divergence 1-10%
- 🟢 **Safe** - Divergence < 1%

### Workflow Assistance
- Tooltips on all action buttons
- Confirmation dialogs for critical actions
- Inline help text for rollout percentages
- Educational content on divergence page
- Status-based filtering
- Real-time updates after mutations

---

## 🎯 Benefits

### For Policy Managers
- ✅ Clear workflow from creation to activation
- ✅ Self-service policy submission
- ✅ Visibility into approval status
- ✅ Rejection feedback loop

### For Admins
- ✅ Centralized approval queue
- ✅ Inline policy review
- ✅ Risk-based recommendations
- ✅ Gradual rollout control
- ✅ Divergence monitoring

### For DevOps Teams
- ✅ Safe deployment with shadow mode
- ✅ Canary deployment support (10%, 50%)
- ✅ Rollback capability
- ✅ Audit trail of all changes

---

## 🔐 Security & Compliance

All pages require:
- JWT authentication (via `policyAPI.ts`)
- RBAC authorization (admin/policy_manager roles)
- Audit logging on all actions
- Secure API communication

---

## 📈 Next Steps

The frontend is now **fully aligned** with the middleware user flows and ready for:
1. Integration testing with middleware API
2. User acceptance testing
3. Production deployment
4. Training documentation

---

## 📚 Related Documentation

- See `middleware/NO_CODE_POLICY_FLOW.md` for backend flow details
- See `middleware/POLICY_MANAGEMENT_UI.md` for architecture
- See `middleware/ADMIN_UI_POLICY_MANAGEMENT.md` for customization flows

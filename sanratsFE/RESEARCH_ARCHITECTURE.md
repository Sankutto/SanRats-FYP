# Research-Grade Architecture Documentation

## Component 1: Tenant-Aware Presentation Layer

This document explains the **novel architectural contribution** of this Proof-of-Concept.

---

## Problem Statement

**The Multi-Tenant Customization Paradox:**
- Traditional approach: Monolithic UI with feature flags → Not scalable, brittle if/else logic
- Naive micro-frontend approach: Hardcoded remotes in webpack.config.js → Requires rebuild for new tenants

**Research Question:**
Can we achieve **true runtime composition** where the UI is dynamically assembled based on tenant-specific requirements without any code changes or rebuilds?

---

## Novel Contribution

### Canon of Component Fluidity
**Principle**: UI components must be independent, swappable, and delivered at runtime.

**Implementation**:
- Micro-frontends are **NOT hardcoded** in webpack.config.js
- Dynamic script injection using [useDynamicRemote.ts](packages/shell/src/hooks/useDynamicRemote.ts)
- Remotes loaded from URLs defined in tenant manifest (fetched at runtime)

**Proof**:
```typescript
// webpack.config.js - NO hardcoded remotes
new ModuleFederationPlugin({
  name: 'shell',
  remotes: {}, // Empty!
  shared: { ... }
})
```

### Canon of Declarative Composition
**Principle**: UI structure must be driven by declarative configuration (JSON Manifest), not imperative code.

**Implementation**:
- Shell pages use generic `<WidgetSlot />` components
- NO `if (tenant === 'A')` logic anywhere in the UI
- Manifest defines what widgets appear where

**Proof**:
```tsx
// Employees.tsx - No tenant-specific logic
<WidgetSlot slotId="employee-header-widget" />
// Widget rendered is determined by manifest, not code
```

---

## Integration Contract

### Tenant Manifest Schema

This is the **contract** between Component 2 (Middleware) and Component 1 (Shell).

**TypeScript Definition**: [manifest.ts](shared/types/manifest.ts)

**Example Manifest**:
```json
{
  "tenantId": "tenant-a",
  "tenantName": "Tech Company",
  "remotes": [
    {
      "id": "tech-onboarding-v1",
      "scope": "techOnboarding",
      "url": "http://localhost:3001/remoteEntry.js",
      "exposedModules": ["./OnboardingWorkflow"]
    }
  ],
  "layout": {
    "pages": {
      "employees": {
        "slots": {
          "employee-header-widget": [
            {
              "id": "widget-onboarding-1",
              "remoteId": "tech-onboarding-v1",
              "module": "./OnboardingWorkflow",
              "order": 1
            }
          ]
        }
      }
    }
  }
}
```

**Middleware Responsibilities**:
1. Expose endpoint: `GET /api/manifests/{tenantId}`
2. Return manifest in above format
3. Shell will dynamically load remotes and render widgets based on this manifest

---

## Core Architecture Components

### 1. useDynamicRemote Hook
**File**: [useDynamicRemote.ts](packages/shell/src/hooks/useDynamicRemote.ts)

**Purpose**: Load remote micro-frontends at runtime without webpack.config.js changes.

**How it works**:
1. Injects `<script>` tag for remote's remoteEntry.js
2. Uses Webpack Module Federation low-level APIs:
   ```typescript
   await __webpack_init_sharing__('default');
   await container.init(__webpack_share_scopes__.default);
   const factory = await container.get(module);
   ```
3. Returns React component

**Why this is novel**:
- Traditional Module Federation requires build-time remote configuration
- This implementation discovers and loads remotes entirely at runtime
- New tenants can be added without touching webpack config

### 2. ManifestProvider Context
**File**: [ManifestContext.tsx](packages/shell/src/contexts/ManifestContext.tsx)

**Purpose**: Fetch and provide tenant manifest to entire application.

**Key Features**:
- Automatically fetches manifest when tenant changes
- Preloads all remotes for performance
- Provides helper methods:
  - `getRemoteById(id)`: Find remote configuration
  - `getWidgetsForSlot(page, slot)`: Get widgets for a specific slot
  - `hasWidgetsInSlot(page, slot)`: Check if slot has widgets

**Integration Point**:
- In production, `manifestService.getManifest()` would call:
  ```typescript
  fetch(`/api/manifests/${tenantId}`)
  ```
- For PoC, uses mock data from [manifestService.ts](packages/shell/src/services/manifestService.ts)

### 3. WidgetSlot Component
**File**: [WidgetSlot.tsx](packages/shell/src/components/WidgetSlot/WidgetSlot.tsx)

**Purpose**: Generic rendering engine - the "heart" of declarative composition.

**Critical Design Principle**: **ZERO tenant-specific knowledge.**

**How it works**:
1. Receives `slotId` prop (e.g., "employee-header-widget")
2. Reads current page from URL
3. Queries manifest: `getWidgetsForSlot(page, slotId)`
4. For each widget:
   - Gets remote configuration
   - Uses `useDynamicRemote` to load component
   - Renders component with props from manifest
5. If no widgets: renders empty/fallback state

**Example Usage**:
```tsx
// In any page
<WidgetSlot
  slotId="payroll-calculator"
  widgetProps={{ employeeId: '123' }}
/>
// Shell doesn't know or care what widget renders
// Manifest controls everything
```

---

## Demonstration Scenarios

### Scenario 1: Component Swap (Employees Page)
**Research Claim**: Different tenants can have different implementations of the same UI slot.

**Implementation**:
- Slot ID: `employee-header-widget`
- Tenant A manifest: Loads Tech Onboarding widget
- Tenant B manifest: Loads Healthcare License widget
- Tenant C manifest: Loads Leave Eligibility widget

**Validation**:
1. Open [Employees page](http://localhost:3000/employees)
2. Switch tenants via header dropdown
3. Observe widget swap without page reload
4. Check Network tab: Only manifest fetch, no rebuild

**Code Reference**: [Employees.tsx:227](packages/shell/src/pages/Employees.tsx#L227)

### Scenario 2: Feature Existence (Payroll Page)
**Research Claim**: Features can exist for some tenants and not others, purely via manifest.

**Implementation**:
- Slot ID: `payroll-calculator`
- Tenant A manifest: Defines Commission Calculator widget
- Tenant B & C manifest: Empty slot (no widget)

**Validation**:
1. As Tenant A, see Commission Calculator
2. Switch to Tenant B/C, calculator disappears
3. No `if (tenant === 'A')` in code - purely manifest-driven

**Code Reference**: [Payroll.tsx:53](packages/shell/src/pages/Payroll.tsx#L53)

### Scenario 3: Multi-Step Workflow (Leave Page)
**Research Claim**: Workflow complexity can be dynamically determined by manifest presence.

**Implementation**:
- Slot ID: `leave-approval-workflow`
- Tenant A manifest: Defines Project Approval widget (step 2)
- Tenant B & C manifest: Empty slot (single-step workflow)

**Logic**:
```typescript
// NOT hardcoded tenant check:
if (hasWidgetsInSlot('leave', 'leave-approval-workflow')) {
  setWorkflowStep(2); // Trigger multi-step
}
// Checks manifest, not tenant ID
```

**Validation**:
1. As Tenant A, request leave → Step 2 appears
2. As Tenant B/C, request leave → Direct approval (no step 2)

**Code Reference**: [Leave.tsx:44](packages/shell/src/pages/Leave.tsx#L44)

---

## Comparison: Before vs. After

| Aspect | Traditional Approach | Our Architecture |
|--------|---------------------|------------------|
| **Remote Configuration** | Hardcoded in webpack.config.js | Runtime discovery from manifest |
| **Tenant Logic** | `if (tenant === 'A')` everywhere | Zero tenant-specific code |
| **Adding New Tenant** | Modify code + rebuild | Add manifest (no rebuild) |
| **UI Composition** | Imperative (code-driven) | Declarative (manifest-driven) |
| **Scalability** | O(n) if/else statements | O(1) generic slot rendering |
| **Research Novelty** | Feature flags (not novel) | Dynamic composition (novel) |

---

## Validation Checklist

### ✅ Can add new tenant without code changes?
**YES** - Just add manifest with new tenant ID and remote configurations.

### ✅ Can swap components for existing tenant without rebuild?
**YES** - Modify manifest, switch tenant in UI, change takes effect immediately.

### ✅ Does shell have zero hardcoded tenant knowledge?
**YES** - Search codebase for `currentTenant.id ===` in pages - none exist except in TenantContext itself.

### ✅ Are remotes truly dynamic (not hardcoded in webpack)?
**YES** - Check [webpack.config.js:65](packages/shell/webpack.config.js#L65) - `remotes: {}`

### ✅ Is composition declarative (manifest-driven)?
**YES** - All widgets rendered via `<WidgetSlot />` which reads manifest, not conditionals.

---

## Production Deployment Considerations

### Middleware Requirements:
1. **Manifest API**: Implement `GET /api/manifests/{tenantId}`
2. **Remote URL Management**: Use CDN URLs instead of localhost
3. **Caching**: Add Cache-Control headers for manifests
4. **Versioning**: Support manifest versioning for rollbacks

### Security:
1. **Remote Validation**: Only load remotes from trusted origins
2. **CORS**: Configure proper CORS headers for remote entry files
3. **CSP**: Add script-src directives for remote URLs

### Performance:
1. **Preloading**: Manifest provider already preloads remotes
2. **Lazy Loading**: Remotes loaded on-demand per page
3. **Caching**: Browser caches remoteEntry.js (with versioning)

---

## Research Contributions

### Academic Claims:
1. **Canon of Component Fluidity**: Demonstrated runtime component loading without build-time dependencies
2. **Canon of Declarative Composition**: Demonstrated zero-conditional UI composition via external manifest
3. **Integration Contract**: Defined precise schema for middleware-shell communication

### Differentiators from Existing Work:
- **Not Feature Flags**: We inject code, not toggle visibility
- **Not Traditional MFE**: We don't hardcode remotes in webpack
- **Not Low-Code Platforms**: We maintain full developer control with TypeScript

---

## Future Enhancements

1. **Manifest Schema Validation**: Add JSON Schema validation for manifests
2. **A/B Testing**: Support multiple widget versions per slot
3. **Conditional Rendering**: Add widget conditions (permissions, features) to manifest
4. **Layout Composition**: Extend to allow full page layout control
5. **Performance Metrics**: Track widget load times and errors

---

## File Structure

```
sanratsFE/
├── shared/
│   └── types/
│       ├── index.ts              # Core types
│       └── manifest.ts           # Manifest schema (Integration Contract)
├── packages/
│   ├── shell/                    # Main application (Host)
│   │   ├── src/
│   │   │   ├── hooks/
│   │   │   │   └── useDynamicRemote.ts    # Runtime remote loader
│   │   │   ├── contexts/
│   │   │   │   └── ManifestContext.tsx    # Manifest provider
│   │   │   ├── components/
│   │   │   │   └── WidgetSlot/
│   │   │   │       └── WidgetSlot.tsx     # Generic rendering engine
│   │   │   ├── services/
│   │   │   │   └── manifestService.ts     # Manifest API (mock)
│   │   │   └── pages/
│   │   │       ├── Employees.tsx          # Scenario 1
│   │   │       ├── Payroll.tsx            # Scenario 2
│   │   │       └── Leave.tsx              # Scenario 3
│   │   └── webpack.config.js              # NO hardcoded remotes
│   └── remote-*/                          # 5 Micro-frontends
│       └── src/
│           └── *.tsx                      # Widget implementations
└── RESEARCH_ARCHITECTURE.md               # This document
```

---

## Conclusion

This architecture successfully demonstrates **true dynamic composition** for multi-tenant SaaS systems. The Shell is a "dumb rendering engine" with zero tenant knowledge, and all customization is driven by external manifests fetched at runtime. This represents a significant improvement over traditional feature flag approaches and naive micro-frontend implementations.

**For Academic Review**: This PoC validates the feasibility of the proposed architectural blueprint and provides concrete implementation evidence for the research claims.

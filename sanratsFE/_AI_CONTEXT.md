================================================================================
                    FRONTEND COMPONENT - AI CONTEXT FILE
              Multi-Tenant SaaS Dynamic Micro-Frontend Architecture
================================================================================

This file provides complete context for any AI assistant working on this project.
Read this file first before exploring the codebase.

================================================================================
SECTION 1: RESEARCH OVERVIEW
================================================================================

RESEARCH PROBLEM: The Multi-Tenant Customization Paradox

Multi-tenant SaaS applications face a fundamental scaling problem. When each 
tenant requires custom UI components, traditional approaches lead to:
- O(n) if-else statements that grow with each tenant
- Build-time coupling requiring rebuild for any tenant change
- Monolithic bundles where all tenants download all code

RESEARCH QUESTION:
Can we achieve true runtime UI composition where the interface is dynamically 
assembled based on tenant requirements without any code changes or rebuilds?

PROPOSED SOLUTION: Dynamic Micro-Frontend Architecture

Two architectural principles called "Canons of Dynamic Frontend Tenancy":

1. Canon of Component Fluidity
   - UI components are loaded at runtime, not bundled at build-time
   - Webpack configuration has zero hardcoded remote URLs
   - New tenants require no webpack or code changes

2. Canon of Declarative Composition
   - UI structure is driven by JSON manifest, not conditional code
   - Shell application has zero tenant-specific if-else logic
   - Generic WidgetSlot component renders any widget based on manifest

================================================================================
SECTION 2: MY COMPONENT
================================================================================

COMPONENT NAME: Tenant-Aware Presentation Layer (Frontend)

This is Component 1 of a 3-component research system:
- Component 1: Frontend (this repository) - MY RESPONSIBILITY
- Component 2: Middleware (Go-based API Gateway) - Team member's work
- Component 3: Backend (Spring Boot microservices) - Team member's work

WHAT I BUILT:
- Shell Application: The host application that coordinates everything
- 5 Remote Micro-frontends: Tenant-specific widgets
- Dynamic Loading Engine: Runtime component injection (useDynamicRemote.ts)
- Manifest System: JSON-driven UI composition
- Integration Layer: Axios interceptors for middleware security headers

TECHNOLOGY STACK:
- React 19 + TypeScript 5
- Webpack 5 with Module Federation
- Tailwind CSS
- React Router v6
- Axios with custom interceptors

================================================================================
SECTION 3: SYSTEM ARCHITECTURE
================================================================================

FOLDER STRUCTURE:
```
sanratsFE/
├── packages/
│   ├── shell/                          # Main host application (Port 3000)
│   │   ├── src/
│   │   │   ├── components/
│   │   │   │   ├── WidgetSlot/         # Generic rendering engine
│   │   │   │   └── Layout/             # Header, Sidebar
│   │   │   ├── contexts/
│   │   │   │   ├── TenantContext.tsx   # Current tenant state
│   │   │   │   └── ManifestContext.tsx # Manifest provider
│   │   │   ├── hooks/
│   │   │   │   └── useDynamicRemote.ts # Runtime loader (CORE NOVELTY)
│   │   │   ├── pages/
│   │   │   │   ├── Employees.tsx       # Scenario 1: Component swap
│   │   │   │   ├── Payroll.tsx         # Scenario 2: Feature existence
│   │   │   │   └── Leave.tsx           # Scenario 3: Workflow variation
│   │   │   └── services/
│   │   │       ├── manifestService.ts  # Manifest fetching (mock)
│   │   │       └── api.ts              # Axios with interceptors
│   │   └── webpack.config.js           # NO hardcoded remotes
│   ├── remote-tech-onboarding/         # Tenant A widget (Port 3001)
│   ├── remote-healthcare-license/      # Tenant B widget (Port 3002)
│   ├── remote-tech-commission/         # Tenant A widget (Port 3003)
│   ├── remote-manufacturing-leave/     # Tenant C widget (Port 3004)
│   └── remote-tech-project-approval/   # Tenant A widget (Port 3005)
└── shared/
    └── types/                          # Shared TypeScript types
```

KEY FILES TO UNDERSTAND:
1. useDynamicRemote.ts - The core novelty. Runtime script injection.
2. WidgetSlot.tsx - Generic renderer. Zero tenant knowledge.
3. ManifestContext.tsx - Fetches and provides tenant manifest.
4. manifestService.ts - Mock manifests defining tenant configurations.
5. webpack.config.js - Empty remotes: {} proving no build-time coupling.

HOW IT WORKS:
1. User logs in, tenant ID stored in TenantContext
2. ManifestContext fetches JSON manifest for that tenant
3. Manifest defines which widgets appear on which pages in which slots
4. When user navigates to a page:
   - WidgetSlot component queries manifest for that slot
   - useDynamicRemote injects <script> tag for remote
   - Webpack Module Federation loads the component
   - Widget renders in the slot
5. All this happens with ZERO tenant-specific code in pages

================================================================================
SECTION 4: DEMONSTRATION SCENARIOS
================================================================================

Three scenarios prove the research claims:

SCENARIO 1: Component Swap (Employees Page)
- Slot: employee-header-widget
- Tenant A sees: Onboarding Workflow widget
- Tenant B sees: License Verification widget
- Tenant C sees: Leave Eligibility widget
- Same slot, completely different components based on manifest

SCENARIO 2: Feature Existence (Payroll Page)
- Slot: payroll-calculator
- Tenant A sees: Commission Calculator widget
- Tenant B sees: Empty (feature doesn't exist)
- Tenant C sees: Empty (feature doesn't exist)
- Feature is not hidden - it literally isn't loaded

SCENARIO 3: Workflow Variation (Leave Page)
- Slot: leave-approval-workflow
- Tenant A: 2-step approval (includes Project Approval widget)
- Tenant B: 1-step approval (no additional widget)
- Tenant C: 1-step approval (no additional widget)
- Workflow complexity determined by manifest, not code

================================================================================
SECTION 5: BASELINE COMPARISON SYSTEM
================================================================================

A separate repository contains a "Traditional Architecture" implementation.
Same UI, same features, but using conventional patterns:
- Hardcoded remotes in webpack.config.js
- Explicit if-else tenant checks in page components
- All widgets bundled together

This baseline exists solely for metrics comparison. It proves the improvement
comes from architecture, not missing features.

The baseline is NOT in this repository - it's a separate project used only
for gathering comparative metrics.

================================================================================
SECTION 6: METRICS AND MEASUREMENT
================================================================================

HOW METRICS WERE GATHERED:

Bundle Size:
- Production builds: npm run build
- Raw size: du -h dist/*.js
- Gzipped: gzip -c file.js | wc -c
- Measured both Shell and each remote separately

Code Complexity:
- grep -r "currentTenant.id ===" pages/*.tsx | wc -l (tenant conditionals)
- wc -l pages/*.tsx (lines of code)
- Counted hardcoded remotes in webpack.config.js

Performance:
- Custom PerformanceMonitor utility using PerformanceObserver API
- Tracks LCP, FID, CLS, TTFB
- Built Diagnostics Dashboard page for real-time viewing

KEY RESULTS:

| Metric                        | Baseline  | Dynamic   | Change   |
|-------------------------------|-----------|-----------|----------|
| JavaScript Bundle Size        | 459 KB    | 143 KB    | -69%     |
| Per-Tenant Transfer Size      | 837 KB    | 152 KB    | -82%     |
| Remote Module Overhead        | 41 KB     | 3 KB      | -93%     |
| Tenant Conditional Statements | 28        | 0         | -100%    |
| Hardcoded Webpack Remotes     | 5         | 0         | -100%    |
| Shell Complexity              | O(n)      | O(1)      | Constant |

TRADE-OFF:
- Initial TTFB: 7ms (baseline) vs 179ms (dynamic) = +172ms
- This is acceptable: one-time cost per session for manifest fetch

================================================================================
SECTION 7: MIDDLEWARE INTEGRATION
================================================================================

The Go middleware (Component 2) requires specific security headers.
This frontend implements:

Required Headers (injected via Axios interceptor):
- X-Tenant-ID: Current tenant identifier
- X-Customization-ID: Specific to each widget
- X-API-Version: Defaults to '1.0.0'
- Authorization: Bearer JWT token

Error Handling:
- 403 CUSTOMIZATION_NOT_AUTHORIZED triggers upgrade modal
- Network failures show error boundaries
- Retry mechanism implemented

Current Integration Status:
- Using mock API (USE_MOCK_API = true in config.ts)
- Headers are injected correctly (verified via Diagnostics Dashboard)
- Ready for real middleware integration

================================================================================
SECTION 8: CURRENT STATUS AND NEXT STEPS
================================================================================

CURRENT STATUS: PoC Complete, Ready for Integration Testing

COMPLETED:
[x] Shell application with dynamic loading
[x] All 5 remote micro-frontends
[x] Manifest-driven composition
[x] All 3 demonstration scenarios
[x] Middleware header integration
[x] Baseline comparison system
[x] Metrics gathering and comparison
[x] Diagnostics Dashboard

NEXT STEPS:
[ ] Full integration test with real Middleware (Go)
[ ] Full integration test with real Backend (Spring Boot)
[ ] Gather additional metrics from integrated system
[ ] Finalize metrics documentation
[ ] Begin research paper writing

================================================================================
SECTION 9: HOW TO RUN
================================================================================

Development:
```bash
cd sanratsFE
npm install
npm run dev
```

This starts all 6 servers:
- Shell: http://localhost:3000
- Remote Tech Onboarding: http://localhost:3001
- Remote Healthcare License: http://localhost:3002
- Remote Tech Commission: http://localhost:3003
- Remote Manufacturing Leave: http://localhost:3004
- Remote Tech Project Approval: http://localhost:3005

Production Build:
```bash
npm run build
```

Toggle Mock/Real API:
Edit packages/shell/src/services/config.ts
Set USE_MOCK_API = false for real middleware

================================================================================
SECTION 10: KEY DOCUMENTATION FILES
================================================================================

In this repository:

Research Documentation:
- RESEARCH_ARCHITECTURE.md - Detailed architecture explanation
- RESEARCH_METRICS.md - All gathered metrics with methodology
- RESEARCH_COMPARISON.md - Side-by-side baseline vs dynamic comparison
- RESEARCH_DIAGRAMS.md - Mermaid diagrams for reports

Integration:
- Final_Integration_Report.md - Middleware integration verification
- Baseline_Project_METRICS_REPORT.md - Traditional system metrics

Preparation:
- QNA_PREPARATION.md - Panel Q&A preparation

================================================================================
END OF CONTEXT FILE
================================================================================

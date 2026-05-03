# SanRats — Research Project Website Brief

> Feed this entire document to an AI website builder. It contains everything needed to create a professional academic research showcase website for a final-year research project at SLIIT.

---

## Project Identity

- **Project Name**: SanRats
- **Full Title**: Metadata-Driven Deep Customization Architecture for Multi-Tenant SaaS Platforms
- **Tagline**: One binding table. Three system layers. Zero tenant-specific conditionals.
- **University**: Sri Lanka Institute of Information Technology (SLIIT)
- **Faculty**: Faculty of Computing
- **Degree**: BSc (Hons) in Information Technology
- **Year**: 2024–2026 (Final Year Research Project)
- **Domain**: Software Architecture, Multi-Tenancy, Cloud Computing, SaaS

---

## Team

### Students (4 Members)

#### Rivin Jayasuriya — Frontend Layer & Research Lead
- **Email**: mail@rivin.me
- **Student ID**: IT22891518
- **Role**: Designed and built the manifest-driven micro-frontend delivery system using React and Webpack Module Federation. Led the research paper writing process for all three papers (RP1, RP2, RP3). Responsible for the presentation layer of the four-stage customization lifecycle ("Deliver" stage).
- **Key Contribution**: Zero-hardcoded-reference micro-frontend shell that maintains O(1) complexity regardless of tenant count. Dynamic script injection, IndexedDB manifest caching with stale-while-revalidate, and generic widget slots that render tenant-specific components without knowing tenant identity.
- **Technologies**: React 19, TypeScript, Webpack 5 Module Federation, TailwindCSS

#### Thusala Piyarisi — Middleware Layer Lead
- **Email**: thusalapi@gmail.com
- **Role**: Designed and built the API gateway and binding table — the central nervous system of the entire architecture. Implemented edge-level validation using Open Policy Agent (OPA) and Rego policies, with Redis-backed caching for sub-millisecond lookups.
- **Key Contribution**: The binding table (a PostgreSQL registry) that serves as the single source of truth for all three system layers. The formalized validation function V(R) = A ∧ M ∧ K that rejects invalid customization requests at the network edge before they consume downstream resources. Short-circuit optimization for standard tenants.
- **Technologies**: Go, Open Policy Agent (OPA/Rego), Redis 7, PostgreSQL 16, Gin framework

#### Avishka Shehan — Backend Layer Lead
- **Email**: shehanwickramasooriya05@gmail.com
- **Role**: Designed and built the annotation-driven extension framework using Spring Boot and Aspect-Oriented Programming (AOP). Created the @ExtensionPoint annotation system with three execution modes and four fallback policies.
- **Key Contribution**: Runtime method interception that replaces all conditional dispatch logic. The binding table determines at runtime which execution mode applies to which tenant at each extension point — no compile-time decisions, no redeployment. Execution modes map to established AOP advice types (Before, After Returning, Around) but are resolved dynamically.
- **Technologies**: Java 23, Spring Boot 3.3.5, AOP (AspectJ), Maven, Flyway

#### Sachila Awandya — Custom Workflow Engine Lead
- **Email**: sachilaawandya@gmail.com
- **Role**: Designed and built the policy-driven workflow orchestration engine (WMC — Workflow Management Core). Applied the customization paradox to workflow management, demonstrating that the binding-table pattern generalizes beyond the three-layer architecture into BPMN workflow orchestration.
- **Key Contribution**: A shared BPMN workflow skeleton with runtime policy-driven service injection, eliminating per-tenant workflow duplication. Three injection points (BEFORE, AFTER, ON_ERROR) with configurable policies for deterministic activity-level service interception. Service registry with protocol-aware discovery.
- **Technologies**: Java/Spring Boot, PostgreSQL, RabbitMQ, Node.js (polyglot services)

### Supervisors

#### Prof. Samantha Thelijjagoda
- **Email**: samantha.t@sliit.lk
- **Role**: Project Supervisor
- **Affiliation**: Faculty of Computing, SLIIT

#### Dr. Dharshana Kasthurirathna
- **Email**: dharshana.k@sliit.lk
- **Role**: Co-Supervisor
- **Affiliation**: Faculty of Computing, SLIIT

---

## The Problem

### What is multi-tenant SaaS?
Multi-tenant Software-as-a-Service platforms serve multiple organizations (tenants) from a single shared codebase and deployment. Think Salesforce, Slack, or any SaaS product — one application, many customers.

### The customization crisis
Enterprise tenants don't accept one-size-fits-all. A healthcare organization needs HIPAA-compliant approval workflows. A manufacturing firm needs shift-based leave policies. A technology company demands project-based commission structures. Each tenant's operational reality diverges from the standard offering.

### How traditional systems handle it (badly)
Developers add conditional branches: `if (tenant === "healthcare") { doThis() } else if (tenant === "manufacturing") { doThat() }`. This creates two cascading problems:

1. **Resource propagation waste**: An invalid customization request travels through the entire service chain — API gateway, authentication, multiple microservices — before being rejected at the business logic layer. Every service wastes compute on a request that should have been stopped at the door.

2. **Codebase fragility**: Every new tenant adds more conditionals. With 10 tenants and 5 customization points, you get 50+ branches scattered across the codebase. Testing becomes harder, bugs multiply, and onboarding a new tenant means touching files across every layer.

### The scale of the problem (measured on our baseline)
- 28 explicit tenant identity checks in the frontend
- 153 if-else conditional statements in the backend
- 5 hardcoded webpack remote references
- Every new tenant requires code changes + rebuild + redeployment

---

## Our Solution

### The core idea
**One database table drives everything.** We call it the binding table — a PostgreSQL registry that maps tenants to extension points to customization services. This single table is the source of truth for the middleware, the backend, and the frontend simultaneously.

### Four-stage customization lifecycle

**1. DEFINE** — Register a tenant's customization as a row in the binding table. Each entry specifies: which tenant, which extension point, which customization service URL, which execution mode (BEFORE/AFTER/REPLACE), and which fallback policy.

**2. VALIDATE** — Before the request reaches any backend service, the middleware checks the binding table and evaluates a formalized validation function:

```
V(R) = A(T_id, C_id) ∧ M(C_id, E_p) ∧ K(C_id, V_s)
```

- A: Does this tenant own this customization? (Authorization)
- M: Is this customization valid for this endpoint? (Mapping)
- K: Is this customization compatible with the current API version? (Compatibility)

If any check fails → immediate rejection. No downstream resources wasted.

**3. EXECUTE** — In the backend, methods are marked with `@ExtensionPoint` annotations. At runtime, an AOP interceptor checks the binding table. If a customization exists for the current tenant, it invokes the tenant's service in the specified mode:
- **BEFORE**: Customization runs first, enriches/modifies input, then default executes
- **AFTER**: Default runs first, result passed to customization for transformation
- **REPLACE**: Default is completely bypassed, customization handles everything

If no customization exists → default logic runs untouched.

**4. DELIVER** — The frontend fetches a JSON manifest (derived from the same binding table) that maps page slots to tenant-specific UI components. The shell dynamically loads the specified components at runtime using Webpack Module Federation. No hardcoded references, no rebuilds.

### Why this matters
Change one row in the binding table → the middleware validates differently, the backend executes differently, the frontend renders different components. **Zero code changes. Zero rebuilds. Zero redeployment.** Adding a new tenant is a database operation, not a development sprint.

---

## The Proof-of-Concept System

### Domain: HR Management Platform
A multi-tenant Human Resource management system serving three industry verticals, each with fundamentally different operational requirements.

### Three Tenant Profiles

| Tenant | Industry | Custom Behaviors |
|--------|----------|-----------------|
| **TechCorp** | Technology | GitHub username validation for employees, project-based commission calculations, tech-specific onboarding workflows, project approval processes |
| **HealthCare Inc** | Healthcare | HIPAA-compliant approval workflows, medical license management, compliance-driven payroll adjustments, healthcare leave categorization |
| **ManufacturingCo** | Manufacturing | Shift-based leave policies, equipment/resource allocation, shop floor attendance tracking, production-based commission |

### System Architecture

```
┌──────────────────────────────────────────────────────┐
│                    End Users                          │
└──────────────────────┬───────────────────────────────┘
                       │
┌──────────────────────▼───────────────────────────────┐
│              FRONTEND LAYER (React)                   │
│  Shell App (Port 4000) + 5 Remote Micro-Frontends    │
│  • Manifest-driven composition                       │
│  • Zero hardcoded references                         │
│  • O(1) shell complexity                             │
│  Ports: 4000 (shell), 4001-4005 (remotes)           │
└──────────────────────┬───────────────────────────────┘
                       │
┌──────────────────────▼───────────────────────────────┐
│            MIDDLEWARE LAYER (Go + OPA)                │
│  API Gateway with edge-level validation              │
│  • V(R) = A ∧ M ∧ K evaluation                      │
│  • Redis-cached binding lookups                      │
│  • Short-circuit for standard tenants                │
│  Port: 8080                                          │
└──────────────────────┬───────────────────────────────┘
                       │
┌──────────────────────▼───────────────────────────────┐
│             BACKEND LAYER (Spring Boot)               │
│  Core Services + Tenant Customization Services        │
│  • @ExtensionPoint annotations (AOP interception)    │
│  • BEFORE / AFTER / REPLACE execution modes          │
│  • USE_DEFAULT / FAIL / RETRY / SKIP fallbacks       │
│  Core: 8081-8085 | Customizations: 8091-8093         │
└──────────────────────┬───────────────────────────────┘
                       │
┌──────────────────────▼───────────────────────────────┐
│               BINDING TABLE (PostgreSQL)              │
│  Single source of truth for all three layers          │
│  + Redis Cache                                        │
│  Ports: 5432 (PostgreSQL), 6379 (Redis)              │
└──────────────────────────────────────────────────────┘
```

### Before vs After — Measured Results

| Metric | Traditional System | Proposed Architecture | Change |
|--------|-------------------|----------------------|--------|
| Frontend tenant conditionals | 28 | 0 | −100% |
| Backend if-else conditionals | 153 | 0 (10 @ExtensionPoint annotations) | −100% |
| Hardcoded webpack remotes | 5 | 0 | −100% |
| Rebuild required for new tenant | Yes | No | Eliminated |
| Shell complexity growth | O(n) — grows with tenants | O(1) — constant | Constant |
| Shell bundle size (gzip) | 122 KB | 142.5 KB | +17% |
| Per-remote widget (gzip) | ~15 KB | ~11 KB | −27% |
| TTFB overhead | 7 ms | 180 ms | +173 ms (one-time) |

**Trade-offs are real and we report them honestly**: The shell is 17% larger (the cost of the runtime composition engine). The first page load takes 173ms longer (one-time manifest fetch, cached after). These are the architectural cost of runtime composition — not bugs, but trade-offs.

### Technology Stack

| Layer | Technologies |
|-------|-------------|
| **Frontend** | React 19, TypeScript, Webpack 5 Module Federation, TailwindCSS, Ant Design |
| **Middleware** | Go 1.25+, Gin, Open Policy Agent (OPA/Rego), Redis 7, PostgreSQL 16 |
| **Backend** | Java 23, Spring Boot 3.3.5, AOP (AspectJ), Maven, Flyway, JJWT |
| **Workflow Engine** | Java/Spring Boot, PostgreSQL, RabbitMQ, Node.js (polyglot) |
| **Infrastructure** | Docker, Docker Compose, PostgreSQL 16, Redis 7 |
| **Admin UI** | React 19, Vite 5, Ant Design, TanStack React Query, Recharts |

### Services Map (14 total)

| Service | Port | Purpose |
|---------|------|---------|
| Middleware (API Gateway) | 8080 | Edge validation, routing, policy enforcement |
| TABEPM Service | 8085 | Platform orchestrator, binding management, auth |
| Employee Service | 8081 | Core employee management |
| Leave Service | 8082 | Leave request handling |
| Attendance Service | 8083 | Attendance tracking |
| Payroll Service | 8084 | Payroll processing (Python/FastAPI — polyglot!) |
| TechCorp Customizations | 8091 | GitHub validation, project commission |
| Healthcare Customizations | 8092 | License management, HIPAA compliance |
| Manufacturing Customizations | 8093 | Shift management, shop floor |
| FE Shell | 4000 | Host micro-frontend application |
| Remote: Tech Onboarding | 4001 | TechCorp employee onboarding widget |
| Remote: Healthcare License | 4002 | Healthcare license management widget |
| Remote: Tech Commission | 4003 | TechCorp commission widget |
| Remote: Manufacturing Leave | 4004 | Manufacturing leave widget |
| Remote: Tech Project Approval | 4005 | TechCorp project approval widget |

---

## Research Papers

### RP1 — The Architecture Paper (IEEE Conference)

**Title**: "An Annotation-Driven Extension Architecture for Deep Customization in Multi-Tenant Software-as-a-Service (SaaS) Platforms"

**Status**: Complete. Blind review version prepared. Targeting IEEE conference submission.

**What it covers**: The full technical architecture — binding table design, edge-level validation with V(R), annotation-driven backend execution with three modes, manifest-driven frontend delivery. Includes empirical evaluation comparing the proposed system against a functionally equivalent traditional baseline.

**Key contributions**:
1. A formalized validation function V(R) = A ∧ M ∧ K that enables early rejection at the network edge, reducing wasted computation from O(n) downstream calls to a single cached lookup
2. Three execution modes (BEFORE/AFTER/REPLACE) that decouple tenant-specific behavior from core code through annotation-driven method interception
3. Manifest-driven late-binding UI delivery that eliminates build-time coupling and hardcoded references
4. Empirical evaluation showing complete elimination of conditional branching (153 → 0 backend, 28 → 0 frontend) with honest trade-off reporting

**Paper format**: 6 pages, IEEE conference format (IEEEtran), 20 references, 3 TikZ figures, 1 results table, 2 equations

**Keywords**: Multi-tenancy, SaaS customization, aspect-oriented programming, policy-driven validation, extension point architecture, binding registry

---

### RP2 — The Theory Paper (Targeting Journal)

**Title**: "The Multi-Tenant Customization Paradox: Formalising the Intrinsic Conflict Between Scalable Shared Codebases and Tenant-Specific Operational Customization in SaaS Architecture"

**Status**: Complete draft. Targeting journal submission (IEEE Transactions on Services Computing or Journal of Systems and Software). Will be expanded from 6-page conference format to 15–30 page journal format.

**What it covers**: The theoretical foundation explaining WHY the customization problem in multi-tenant SaaS is structurally inherent, not just an engineering challenge. Formally proves that maximizing codebase unity and customization depth simultaneously is impossible.

**The core theorem (MTCP)**:
> For any multi-tenant system S with 2+ tenants and non-identical customization requirements: it is impossible to simultaneously achieve U(B) = 1 (perfect codebase unity) AND D_agg(T) = 1 (full customization depth).

**Key contributions**:
1. **Formal MTCP definition** with impossibility proof — proves the paradox arises from the mathematical structure of multi-tenancy itself
2. **Paradox Coefficient P(S)** = H(C) × n / |B| — quantifies paradox intensity using entropy of customization requirements
3. **Five-dimensional customization taxonomy** — Data, Workflow, UI/UX, Business Logic, Integration — each contributing differently to the conflict
4. **Feasibility Region** F = {(u, d) : u + d ≤ 1 + α(B)} — defines what's achievable given architectural sophistication α
5. **Asymptotic inescapability** — as customization surface grows unboundedly, no architecture can maintain both full unity and full depth
6. **Cost-complexity framework** comparing four resolution strategies (Configuration, Extension Points, Composition, Metadata-Driven) with their scaling thresholds

**The relationship to RP1**: RP2 provides the theory; RP1 provides the solution. RP2 proves the paradox exists and is inescapable. RP1's architecture achieves α ≈ 0.8 (metadata-driven + composition hybrid), maximizing the feasibility region within the paradox constraints.

**Analogy**: The MTCP is to multi-tenant SaaS what the CAP theorem is to distributed systems — a fundamental impossibility result that reframes architectural decisions as trade-off navigation rather than problem elimination.

**Paper format**: Currently 6 pages IEEE conference format with 5 TikZ figures, 3 theorems, 5 formal definitions, 12 references. Will be expanded for journal submission.

**Keywords**: Multi-tenancy, SaaS Architecture, Customization, Software Product Lines, Architectural Trade-offs

---

### RP3 — The Workflow Paper (IEEE Conference)

**Title**: "Policy-Driven Service Orchestration for Multi-Tenant Workflow Platforms: A Runtime Injection Approach"

**Status**: IEEE paper draft complete. Implementation prototype functional.

**What it covers**: Applies the customization paradox to workflow management specifically. In traditional BPMN systems, each tenant gets a copied-and-modified workflow — creating O(n) artifacts for n tenants. RP3 proposes a shared BPMN skeleton with policy-driven runtime service injection.

**The core idea**: Instead of copying workflow models per tenant, maintain ONE shared workflow skeleton. Tenant-specific behavior is injected at runtime through configurable policies that specify which external service to call at which workflow activity, under what conditions.

**Key contributions**:
1. **Policy-driven orchestration model** — separates workflow control-flow from business logic; shared skeleton with dynamic injection
2. **Runtime service injection** with three injection points: BEFORE (pre-activity), AFTER (post-activity), ON_ERROR (failure handler)
3. **Formal policy model**: P = ⟨s, t, g, a, q, f, v⟩ (scope, trigger, guard, action, quality constraints, failure action, version)
4. **Deterministic execution ordering** via stable sort over (priority, specificity, version, id)
5. **Service registry** with protocol-aware discovery for polyglot services
6. **Injection execution tracing** — immutable audit ledger of every injected service call

**Evaluation framework** (four system configurations):
- B1: Model-per-tenant (traditional baseline)
- B2: Shared workflow, no injection (lower-bound baseline)
- P1: Shared workflow + policy-driven injection (proposed)
- P2: P1 + resilience controls (retry, timeout, fallback)

**Scaling comparison**:

| Metric | Traditional (B1) | Policy-Driven (P1) |
|--------|-------------------|---------------------|
| Workflow files for 100 tenants | 100 | 1 |
| Tenant onboarding time | 2–4 hours | ~5 minutes |
| Hot-swap business logic at runtime | No | Yes |
| Service implementation language | Java only | Any (REST) |
| Failure isolation | Coupled to workflow | Isolated per injection |
| Audit trail | Limited | Full execution trace |

**Implementation stack**: Java/Spring Boot engine, PostgreSQL (policies + traces), RabbitMQ (async), Node.js polyglot services (fraud-check, risk-assessment, compliance-check, notification)

**The relationship to RP1 & RP2**: RP3 demonstrates that the architecture pattern generalizes beyond HR SaaS into workflow orchestration. Where RP1 addresses customization across system layers (middleware → backend → frontend), RP3 addresses customization within workflow processes (activity-level injection). Both are grounded in RP2's theoretical framework.

**Keywords**: Multi-tenancy, Workflow Orchestration, BPMN, Policy-Driven Architecture, Runtime Service Injection, Microservices

---

### How the Three Papers Connect

```
RP2 (Theory)
"The paradox exists and is mathematically inescapable"
    │
    ├──► RP1 (Architecture Solution)
    │    "Here's how to maximize the feasibility region
    │     across middleware, backend, and frontend layers"
    │    α ≈ 0.8 (metadata-driven + composition hybrid)
    │
    └──► RP3 (Domain Generalization)
         "The same pattern works for workflow orchestration —
          shared skeletons + policy-driven injection"
         Proves the approach isn't domain-specific
```

**RP2** asks: "Why is this hard?"
**RP1** answers: "Here's an architecture that manages it across all system layers."
**RP3** answers: "And it generalizes to workflow orchestration too."

---

## Project Timeline & Journey

### Phase 1: Foundation (January–March 2024)
- **Jan 2024**: Project inception. Initial repository setup for frontend, backend, and middleware layers.
- **Feb 2024**: Literature review begins across four domains: multi-tenancy patterns, policy-as-code, AOP extensibility, micro-frontends.
- **Mar 2024**: Basic API gateway functionality implemented. Policy Agent (OPA) integration started. Backend microservices structure established.
- **Key decision**: Each team member owns one architectural layer. Integration happens through the binding table.

### Phase 2: Core Development (April–July 2024)
- **Apr 2024**: Version negotiation system built. Circuit breaker pattern implemented for resilience. Middleware integration tests.
- **May 2024**: Microservice architecture split — individual services for Employee, Leave, Payroll, Attendance. Dynamic engine implementation.
- **Jun 2024**: TABEPM (Tenant-Aware Backend Extension Point Manager) schemas designed. Database migration scripts created.
- **Jul 2024**: Admin UI initialized (React + Ant Design + TypeScript). Tenant configuration and route policy management. Observability handlers and metrics.

### Phase 3: System Integration (August–October 2024)
- **Aug 2024**: Customization authorization system with V(R) validation. Version mismatch detection and tracking.
- **Sep 2024**: TABEPM service module completed with comprehensive tests. Frontend migrated to Vite configuration. No-code UI middleware features.
- **Oct 2024**: Multiple feature integration PRs merged. Documentation and README files created across all components.

### Phase 4: Refinement & Research (November 2024 – January 2025)
- **Nov–Dec 2024**: Performance optimizations. Circuit breaker enhancements. TABEPM service finalization.
- **Jan 2025**: Backend feature completion — default business logics for all three tenants. Annotation integration (@ExtensionPoint framework). Tenant-specific customization services deployed.

### Phase 5: Validation & Integration (February–March 2025)
- **Feb 2025**: Policy management routes finalized. Endpoint policy management. Customization route system.
- **Mar 2025**: Validation API completed. JWT authentication flow. Frontend UI updates. Middleware demo page and validation flow. Docker architecture implementation. Full system integration across all layers.

### Phase 6: Research Paper Writing (February–April 2026)
- **Feb 2026**: Policy approval dashboard. Metrics validation begins — **the metrics crisis** (see below).
- **Mar 2026**: Docker optimization. Swagger/OpenAPI documentation. Paper writing in earnest — three deliberate revision passes.
- **Apr 2026**: AI critical review process. Supervisor and peer review feedback incorporated. Blind review version prepared. RP2 (MTCP) drafted. RP3 (WMC) drafted.

### The Metrics Crisis — A Story of Academic Integrity

During paper preparation (February–March 2026), the team re-verified **every claimed metric** using consistent methodology. Three major problems were discovered:

**Problem 1: "69% Bundle Size Reduction" — WRONG**
The original measurement compared development-mode raw output (459 KB) against production-mode gzip output (143 KB) — different build modes, different compression. When measured honestly (both production gzip), the proposed architecture's shell is actually **17% larger** due to the runtime composition engine.

**Problem 2: "42 Backend Conditionals" — INFLATED**
The count likely included private helper methods and non-tenant logic. Verified count: 5 dispatch blocks with 15 tenant-specific branches (later updated to 153 for the full codebase scan across all service files).

**Problem 3: CPU & Database Numbers — NEVER MEASURED**
CPU usage (78% → 54%) and database connections (450 → 310) appeared in presentation materials as "planned experiments" but the load testing was never actually completed.

**The team's decision**: Drop all unverifiable numbers. Report only what can be reproduced using documented commands. This cost impressive-looking statistics but maintained scientific integrity. The architectural contribution stands on its own: complete elimination of conditional branching, cross-layer consistency, and honest trade-off documentation.

> "We chose transparency over impressive-looking numbers. Reviewers check for hidden costs — acknowledging trade-offs builds trust. Honest reporting is what separates a research paper from a marketing document."

### Review Journey
- **First AI peer review**: Scored 5–7/10. Identified 11 actionable items.
- **All 11 items addressed**: Added Salesforce comparison, scoped V(R) completeness claim, clarified TTFB scope, added concrete consistency bug example, acknowledged conditional counting limitations, expanded references.
- **Second review**: Scored 7–9/10. 6 additional polish items addressed.
- **Verdict**: Improved from "Reject" to "Weak Accept / Borderline."
- **Supervisor review**: Feedback on theory framing incorporated.
- **Peer review**: Feedback on fallback mechanisms and title clarity addressed.

---

## What Makes This Research Novel

### The gap we identified
Existing work treats validation, execution, and delivery as separate concerns with independent configuration mechanisms. No prior work integrates metadata-driven patterns consistently across all three functional layers through a single source of truth.

Specifically:
- **MiSC-Cloud** (Nguyen et al., 2019) handles backend execution but lacks pre-backend validation
- **OPA research** (Balint, Mao et al.) focuses on identity-based access control, not customization entitlement
- **Module Federation** implementations use build-time configuration, not runtime manifest resolution
- **Salesforce Force.com** achieves deep customization but requires proprietary languages (Apex) and closed database structures

### Our contribution
**Integration, not invention.** OPA, AOP, and Module Federation each exist independently. The contribution is their orchestration through a single binding table that ensures cross-layer consistency. This is explicitly stated in the papers — we claim the architecture pattern, not the individual tools.

### What this enables
- Tenants implement customizations as standard REST microservices in any language — no proprietary constraints
- Adding a new tenant = inserting a database row. No code changes at any layer.
- Consistency bugs eliminated — it's impossible for the UI to show a feature that the middleware has deactivated, because both read from the same table
- The theoretical foundation (RP2) proves this class of problem is inherent to multi-tenancy, not just an engineering shortcoming

---

## Website Design Notes

### Suggested sections/pages
1. **Home/Hero** — Project title, tagline, team photo placeholder, key stats (153 → 0 conditionals, 3 papers, 4 members)
2. **The Problem** — Visual explanation of the customization crisis with before/after diagrams
3. **Our Solution** — The four-stage lifecycle, binding table concept, architecture diagram
4. **The System** — Interactive architecture diagram, technology stack, services map
5. **Research Papers** — Cards for RP1, RP2, RP3 with abstracts, status, and the connection diagram
6. **Team** — Individual profiles with roles, contributions, technologies
7. **Timeline/Journey** — Visual timeline from Jan 2024 to Apr 2026, including the metrics crisis story
8. **Results** — Before/after comparison table, key metrics, honest trade-offs
9. **Publications** — Paper details, target venues, download links for PDFs when available

### Visual identity suggestions
- Clean, academic aesthetic — think IEEE/ACM paper style translated to web
- Color coding for the three layers: blue (frontend), orange/amber (middleware), green (backend), gold (binding table)
- Architecture diagrams should be prominent — they tell the story
- The "before vs after" comparison should be visually dramatic
- Highlight the integrity story (metrics crisis) — it's a differentiator

### Key visuals needed
1. Architecture overview diagram (4-stage lifecycle with binding table at center)
2. V(R) validation flow diagram
3. Three execution modes comparison (BEFORE / AFTER / REPLACE)
4. Before vs After metrics comparison
5. Three-paper connection diagram (RP2 → RP1 + RP3)
6. Project timeline visualization
7. Technology stack logos/icons

---

## Quick Reference — Key Numbers

| Stat | Value |
|------|-------|
| Team members | 4 students + 2 supervisors |
| Research papers | 3 (RP1 architecture, RP2 theory, RP3 workflow) |
| Total services in POC | 14 (middleware + backend core + customizations + frontend) |
| Tenants demonstrated | 3 (TechCorp, Healthcare, Manufacturing) |
| Backend conditionals eliminated | 153 → 0 (−100%) |
| Frontend conditionals eliminated | 28 → 0 (−100%) |
| Hardcoded references eliminated | 5 → 0 (−100%) |
| Shell complexity | O(n) → O(1) |
| Shell bundle overhead | +17% (142.5 KB vs 122 KB) |
| TTFB overhead | +173 ms (one-time, cached after) |
| References cited (RP1) | 20 |
| Formal theorems (RP2) | 3 |
| Development period | Jan 2024 – Apr 2026 |

---

*This document was prepared for use as a comprehensive brief to build a research project showcase website. All information is based on verified project artifacts, published papers, and documented metrics.*

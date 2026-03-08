# Paper Writing Journey — SanRats Research Team

> Prepared for: Prof. Samantha Thelijjagoda & Dr. Dharshana Kasthurirathna
> Team: Rivin Jayasuriya, Thusala Piyarisi, Sachila Awandya, Avishka Shehan
> Date: March 2026

---

## 1. Research Foundation

### Literature Review
We conducted a structured literature review across four domains relevant to multi-tenant SaaS customization:

- **Multi-tenancy patterns**: Chong & Carraro (2006) on SaaS maturity models, Bezemer & Zaidman (2010) on variability-driven complexity, Kabbedijk & Jansen (2011) on variability patterns
- **Policy-as-code**: Balint & Puspok (2018) on OPA evaluation, Mao et al. (2025) on OPA in multi-tenant gateways with 14M daily calls
- **AOP extensibility**: Kiczales et al. (1997) foundational AOP paper, application to cross-cutting concerns in enterprise systems
- **Micro-frontends**: Peltonen et al. (2021) multivocal literature review, Fedytskyi (2025) on Module Federation in regulated fintech environments
- **Non-intrusive customization**: Nguyen et al. (2019) MiSC-Cloud framework — identified as closest related work
- **Industry practice**: Weissman & Bobrowski (2009) on Salesforce Force.com architecture — added after external review identified this as a gap

### Gap Identification
Through systematic comparison, we identified that no existing work integrates metadata-driven patterns consistently across all three functional layers (validation, execution, delivery) through a single source of truth. Existing approaches address layers in isolation:
- MiSC-Cloud handles execution but lacks pre-backend validation
- OPA research focuses on identity-based access, not customization entitlement
- Module Federation implementations use build-time configuration, not runtime manifest resolution

This gap became the foundation of our paper's contribution.

---

## 2. Proof-of-Concept Development

### Team Structure
Each team member owned one architectural layer, with integration handled collaboratively:

| Member | Component | Technology |
|--------|-----------|-----------|
| Member 1 | Middleware + Binding Table | Go, OPA (Rego), Redis, PostgreSQL |
| Member 2 | Backend Extension Framework | Spring Boot, AOP (@ExtensionPoint) |
| Member 3 | Frontend Delivery Layer | React, Webpack Module Federation |
| Member 4 | Integration + Evaluation | Docker Compose, baseline comparison |

### Baseline Construction
We built a **functionally equivalent traditional implementation** using:
- Hardcoded webpack remote references (5 remotes)
- If/else tenant dispatch blocks in backend services
- Explicit `currentTenant.id ===` checks in frontend pages

This baseline was critical for honest comparison. Both implementations use the same HRM domain (employee management, leave processing) with 3 tenants and 5 remote widgets.

---

## 3. The Metrics Crisis — Academic Integrity

This was the most difficult phase. During paper preparation, we re-verified **every claimed metric** using consistent methodology (production builds, gzip compression, automated grep). Three major problems were discovered:

### Problem 1: "69% Bundle Size Reduction" — WRONG
- **Original claim**: Dynamic architecture reduces bundle by 69%
- **What happened**: The original measurement compared development-mode raw output (459 KB) against production-mode gzip output (143 KB) — different build modes, different compression
- **Corrected measurement**: Both repos built with `webpack --mode production`, measured with `gzip -c file | wc -c`. Result: dynamic shell is actually **17% larger** (142.5 KB vs 122 KB) due to the runtime composition engine. Per-remote bundles are 27% smaller.
- **What we reported**: The honest numbers. The architectural benefit is O(1) scalability, not raw size at 3 tenants.

### Problem 2: "42 Backend Conditionals" — INFLATED
- **Original claim**: 42 tenant-specific conditionals in backend
- **What happened**: The count likely included private helper methods and non-tenant logic
- **Corrected measurement**: Systematic grep on baseline repo found 5 if/else-if dispatch blocks containing 15 tenant-specific branches (3 tenants x 5 blocks)
- **What we reported**: "5 dispatch blocks with 15 branches" — precise, verifiable, reproducible

### Problem 3: CPU/DB Connection Numbers — NEVER MEASURED
- **Original claim**: CPU usage dropped from 78% to 54%, DB connections from 450 to 310
- **What happened**: Our internal project notes (PRESENTATION_POINTS.md) explicitly stated "Pending: Performance benchmarking experiments, Load testing validation." The load testing was planned but never completed.
- **What we did**: Dropped these metrics entirely from the paper. We report only what we can reproduce.

### Decision
We chose to report **only verified, reproducible numbers**. This cost us impressive-looking metrics but gained scientific integrity. The architectural contribution stands on its own: complete elimination of conditional branching, cross-layer consistency through a single binding table, and honest documentation of trade-offs (17% bundle overhead, 173ms TTFB).

---

## 4. Writing Process — Three Deliberate Revision Passes

### Pass 1: Language Cleanup
We created a WRITING_TONE.md style guide based on IEEE CS conventions and top SE papers (ESEC/FSE, ICSE, IST). Key rules enforced:
- Active voice for contributions, passive OK for setup descriptions
- Specific numbers instead of vague claims ("reduced by 97%" not "significantly reduced")
- Plain naming: all branded jargon was removed:
  - "TABEPM" (6 occurrences) → "the binding table"
  - "Sentinel Middleware" (4 occurrences) → "the middleware"
  - "WidgetSlot" (3 occurrences) → "widget slots"
  - "operationalizes" (2 occurrences) → "manages"
- Words banned: utilize, leverage, robust, paradigm, holistic, facilitate

### Pass 2: Component Rebalancing
The initial draft over-represented the backend (34 lines) and under-represented the middleware (13 lines). Since the middleware + binding table is our core novelty, we:
- Expanded middleware section: added cost equation (C_trad vs C_edge), V(R) completeness argument, edge validation rationale
- Tightened backend section: removed verbatim code snippet, compressed fallback policies to inline list, kept theoretical contribution (execution mode formalization)
- Kept frontend minimal: it completes the lifecycle but isn't a separate major contribution

### Pass 3: Theory Focus
The paper initially read like "we built this with Go/Spring Boot/React." We restructured:
- **Section III (Methodology)**: Describes the ARCHITECTURE — no technology names. OPA, AOP, and Module Federation are kept because they are theoretical tools/techniques, not implementation choices.
- **Section IV (Results)**: Describes the IMPLEMENTATION — all technology names (Go, PostgreSQL, Redis, Spring Boot, React) appear here in the POC setup paragraph.
- This separation transforms the paper from a project report into an architectural contribution.

---

## 5. External Validation — AI Peer Review

We submitted the complete paper to an AI-powered review process simulating IEEE conference review standards. The review evaluated: abstract quality, introduction strength, related work depth, methodology rigor, results validity, novelty, writing quality, and figures.

### Feedback We Addressed
| Feedback | Action Taken |
|----------|-------------|
| Missing Salesforce/SAP comparison | Added paragraph in Related Work differentiating our non-intrusive approach from Salesforce's proprietary data virtualization |
| V(R) completeness claim too strong | Scoped to "customization entitlement validation"; noted quotas/rate-limits as orthogonal concerns |
| 173ms TTFB not clearly scoped | Clarified: session-initial only (manifest fetch), not per-request; subsequent navigation uses cache |
| "Consistency bugs" claim vague | Added concrete example: tenant sees UI component but gets 403 because binding was deactivated |
| Conditional counting is "toy metric" | Acknowledged limitation in Threats to Validity; noted Cyclomatic Complexity as future work |
| 10 references feels thin | Added 2 new references (Salesforce architecture, SaaS customization survey) |

### Feedback We Chose NOT to Act On (With Reasoning)
| Feedback | Why We Declined |
|----------|----------------|
| Run SonarQube for Cyclomatic Complexity scores | Would require changing the entire metrics methodology mid-project. Our conditional counts are grep-verified and reproducible. Acknowledged as a limitation. |
| Conduct 100-tenant scalability study | No infrastructure available. The O(1) claim is architectural and clearly labeled as such. Addressed in Future Work. |
| Provide full latency breakdown of 173ms | Docker environment not available for re-measurement. Acknowledged in the discussion. |
| Use "metadata-driven registry" instead of "binding table" | Our style guide says: "if a reviewer would need to look up what a term means, don't use it." "Binding table" is plain and immediately understood. |

---

## 6. Key Design Decisions and Rationale

### Why we acknowledge trade-offs openly
The paper reports a 17% larger shell bundle and 173ms TTFB overhead. Many student papers hide costs to make results look better. We chose transparency because:
1. Reviewers check for hidden costs — acknowledging them builds trust
2. The trade-offs are the architectural cost of runtime composition, not a design flaw
3. Honest reporting is what separates a research paper from a marketing document

### Why "integration" is the contribution, not individual techniques
The paper states: "The key contribution is not any individual technique — OPA, AOP, and Module Federation each exist independently — but their integration through a single binding table." We deliberately framed it this way because:
1. Claiming OPA or AOP as novel would be dishonest
2. The genuine contribution is the cross-layer coordination pattern
3. This framing is defensible and honest

### Why we kept the Mao et al. preprint reference
It's the best available source for OPA usage in multi-tenant gateways (14M daily calls). We supplemented it with additional peer-reviewed references to ensure the related work isn't grounded solely on a preprint.

---

## 7. Verification Checklist

| Check | Status |
|-------|--------|
| Both repos built in production mode with identical webpack config | Verified |
| Bundle sizes measured with `gzip -c \| wc -c` (consistent methodology) | Verified |
| Frontend conditionals verified by grep: 28 `currentTenant.id ===` checks | Verified |
| Backend conditionals verified by grep: 5 dispatch blocks, 15 branches | Verified |
| Dynamic repo verified: 0 hardcoded tenant conditionals | Verified |
| All 10+ references verified as real publications with correct metadata | Verified |
| No fabricated or estimated numbers in final paper | Verified |
| Trade-offs (bundle overhead, TTFB) documented honestly | Verified |
| Middleware latency | Not yet verified (Docker environment unavailable) |
| CPU/DB metrics | Dropped (never load-tested) |

---

## 8. Paper Statistics

- **Word count**: ~3,800 (within IEEE 6-page limit)
- **References**: 12 (expanded from initial 10)
- **Figures**: 3 (Architecture overview, V(R) decision flow, Execution mode comparison)
- **Tables**: 1 (Architectural comparison with 8 metrics)
- **Equations**: 2 (C_trad cost model, V(R) validation function)
- **Revision passes**: 3 (language, balance, theory focus) + 1 review-response pass

---

*This document records our paper writing process for transparency. The architectural contributions — cross-layer consistency through a single binding table, edge-level customization entitlement validation, and formalized execution modes — represent genuine additions to the multi-tenant SaaS literature, validated through honest empirical evaluation.*

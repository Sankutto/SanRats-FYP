# Internal Context — Research Paper Progress Tracker
> CRITICAL: Read this file first if context was lost. Last updated: Session 2, after Q2 analysis

## THE PAPER'S CORE IDENTITY

**Title**: "Cross-Layer Validation and Annotation-Driven Extension Architecture for Deep Customization in Multi-Tenant SaaS"

**What this paper IS**: An architecture contribution with empirical evaluation. We propose a novel framework for managing deep customization in multi-tenant SaaS across all system layers.

**What the code IS**: A proof-of-concept (POC) that validates the architecture. The codebase exists to generate metrics and prove the architecture works. It is NOT the contribution itself.

**The Novel Theory We Introduce**:
1. **Customization Lifecycle Framework**: Define → Validate → Execute → Deliver. A single metadata-driven pipeline manages customizations across all layers.
2. **Sentinel Validation Function V(R)**: V(R) = A(T_id, C_id) ∧ M(C_id, E_p) ∧ K(C_id, V_s) — formalizes early rejection of invalid customization requests at the network edge.
3. **Annotation-Driven Method Execution Hierarchy**: @ExtensionPoint with 3 execution modes (BEFORE/AFTER/REPLACE) and fallback policies (USE_DEFAULT/FAIL/RETRY/SKIP) — formalizes how tenant-specific logic overrides core behavior. Modes map to standard AOP advice types: Before, After Returning, Around [Kiczales].
4. **Single Binding Registry (TABEPM)**: One PostgreSQL table maps tenant → extension point → customization service. This single source of truth drives middleware validation, backend execution, AND frontend manifest composition.
5. **Manifest-Driven UI Delivery**: The binding state generates tenant-specific UI manifests consumed at runtime — completing the lifecycle without code changes.

**What makes this novel** (the gap we fill):
- Existing work treats validation, execution, and delivery as separate concerns
- No one has unified all three through a single metadata-driven binding registry
- Each individual technique exists (OPA, AOP, Module Federation) — our contribution is the **integrated architecture** and **lifecycle formalization**
- Q2 research CONFIRMED: both Perplexity and Gemini found no direct precedent for our integrated approach

## Paper Format & Constraints
- IEEE conference paper, **6-page limit**
- 3-member team: Middleware (Go), Backend (Spring Boot), Frontend (React)
- Rivin is writing the full paper
- Frontend = delivery stage, NOT a separate methodology section
- Drop standard infra (circuit breaker, load balancing) — not contributions

## WORKFLOW RULE
- **Step by step**. AI gives prompts → user pastes in research tools → user pastes output → AI analyzes → we write TOGETHER paragraph by paragraph.
- **Do NOT write entire sections without user input.** (Lesson learned.)

## Current Section Status

| Section | Status | File |
|---------|--------|------|
| Abstract | NOT STARTED (write LAST — needs verified numbers) | — |
| I. Introduction | IN text.txt (needs rewrite — remove wrong numbers from contributions) | text.txt |
| II. Related Work | APPROVED — reviewed together | text.txt |
| III-A. Binding Registry | APPROVED — reviewed together | text.txt |
| III-B. Sentinel Middleware | APPROVED — reviewed together | text.txt |
| III-C. Backend Extension | APPROVED — reviewed together | text.txt |
| III-D. Frontend Delivery | APPROVED — reviewed together | text.txt |
| IV. Results | NEEDS FULL REWRITE (wrong metrics: 69% bundle, 42 conditionals, CPU/DB) | text.txt |
| V. Conclusion | NEEDS REWRITE (remove wrong numbers, add honest trade-offs) | text.txt |
| References | 10 compiled in IEEE format | text.txt |

**METRICS AUDIT (March 2026)**: Full re-measurement done. See `RP/METRICS_CORRECTIONS.md` and `research-outputs/q3-analysis.md`.

**NOTE**: text.txt has the full paper. Sections II through III-D were reviewed step by step. Sections I, IV, V, and Abstract need rewriting with corrected metrics.

## Final Reference List (10 refs)

| # | Citation | Venue | DOI |
|---|----------|-------|-----|
| [1] | Chong & Carraro (2006) — SaaS maturity model | Microsoft Tech Rep | N/A |
| [2] | Bezemer & Zaidman (2010) — Multi-tenant maintenance | CSMR (ACM) | N/A |
| [3] | Kabbedijk & Jansen (2011) — Variability patterns | ICSOB, LNCS 6999 | 10.1007/978-3-642-21544-5_13 |
| [4] | Nguyen et al. (2019) — MiSC-Cloud | **ESEC/FSE 2019 (ACM)** | **10.1145/3338906.3340452** |
| [5] | Mao, Ma, Li (2025) — OPA gateway | Preprints | N/A |
| [6] | Bálint & Püspök (2018) — OPA evaluation | MaCS | N/A |
| [7] | Kiczales et al. (1997) — AOP seminal | ECOOP, LNCS 1241 | 10.1007/3-540-63089-9_21 |
| [8] | Mahdavi-Hezaveh et al. (2021) — Feature toggles | ESE Vol.26 | 10.1007/s10664-020-09901-z |
| [9] | Peltonen, Mezzalira, Taibi (2021) — MFE survey | IST Vol.136 | 10.1016/j.infsof.2021.106571 |
| [10] | Fintech MFE (2024) | IEEE Access | needs verification |

### Optional [11] (if space permits):
Nordli, Nguyen, Chauvel, Song (2020) — "Event-based customization of multi-tenant SaaS using microservices" — COORDINATION 2020, DOI: 10.1007/978-3-030-50029-0_11

## Key Differentiation Points (for writing)

**vs Nguyen/MiSC-Cloud [4]** (CLOSEST competitor — 5 papers from same SINTEF group):
- They: isolated microservices via authorized API calls. Synchronous triggering. No edge validation. No execution modes. No fallback policies. No frontend. Backend-only Tenant Manager.
- We: V(R) validation at edge + 3 formalized execution modes + 4 fallback policies + cross-layer TABEPM + manifest-driven frontend delivery.
- Their follow-up [Nordli 2020] adds event-based triggering but still no edge validation or formalized modes.

**vs Mao et al. [5]**: They use OPA for security/RBAC. We use OPA for customization entitlement validation. Different problem.

**vs Kiczales AOP [7]**: Traditional AOP = logging, security. We use AOP for tenant-specific method override with BEFORE/AFTER/REPLACE modes (mapping to Before/After Returning/Around advice types). Novel application domain.

**vs Peltonen MFE [9]**: Survey identifies MFE patterns. We apply manifest-driven runtime composition for per-tenant customization delivery. Existing work uses global configs, not per-tenant manifests.

**vs Feature flags [8]**: Flags scale O(n) with interdependencies. Our binding table scales O(1) per lookup with no flag interdependencies.

**vs IcETRAN 2024 Dynamic MFE**: They use global external repository for UI orchestration. We use per-tenant manifests driven by the binding registry. No multi-tenant awareness in their work.

## Research Completed

### Q1 — Related Work (DONE)
- `research-outputs/q1-related-work.md` — Gemini Deep Research output (comprehensive, ~39 sources → filtered to 10)
- `research-outputs/q1-followup-missing-refs.md` — 5 missing critical references filled
- **Result**: Section II drafted and reviewed together. Solid.

### Q2 — Methodology Academic Precedent (DONE)
- `research-outputs/q2-methodology.md` — Perplexity + Gemini outputs (raw)
- `research-outputs/q2-analysis.md` — Full analysis with actionable findings
- **Key findings**:
  - Nguyen/Song group has 5 papers (2018→2020), not just one. Full trajectory documented.
  - BEFORE/AFTER/REPLACE maps to standard AOP advice types — grounds our modes in established theory
  - No one does: edge customization validation, per-tenant manifest MFE, cross-layer binding registry
  - Updated [4] to ESEC/FSE 2019 with DOI
  - Only change needed: add 1 sentence in Section III-C about AOP advice type mapping

### Q3 — Results Validation (DONE — CORRECTED)
- `research-outputs/q3-analysis.md` — Updated with verified metrics (March 2026)
- **Baseline repo cloned and re-measured**: https://github.com/Sankutto/SanRats-baseline-FYP.git
- **Key corrections**: 42 backend conditionals -> 21 (use "5 blocks / 15 branches"); 69% bundle reduction -> dynamic is slightly bigger at 3 tenants; CPU/DB metrics dropped (never load-tested)
- **Confirmed**: 28 FE conditionals -> 0, 5 webpack remotes -> 0, O(1) scalability
- `RP/METRICS_CORRECTIONS.md` — Teammate explanation document

## Paper Reading Setup
- **Semantic Scholar API**: Works via curl for metadata/abstracts (rate limited — space out calls)
- **arXiv/open access**: Can read full papers ([8] and [9] available)
- **PDFs**: User can download to `RP/references/` and I can read them directly
- **Collected abstracts + related papers**: `references/PAPER_ABSTRACTS.md` (10 current refs + 7 related papers with open-access links)

## Existing Formalizations (from MW member, in figures/)
- V(R) = A(T_id, C_id) ∧ M(C_id, E_p) ∧ K(C_id, V_s) → figures/v_r_formula.png
- C_trad = E_gw + Σ E_ms_i + E_db vs C_prop = E_sentinel → figures/resource_consumption.png
- Efficiency gain η = (1 - T_sentinel/T_trad) × 100 = 97% → figures/efficiency_gain.png
- Results table: Latency 180→5.4ms, CPU 78→54%, DB 450→310 → figures/results_table.png

## Conversation Flow
1. Q1 prompt output received (Gemini Deep Research — related work)
2. Analysis: identified 10 usable refs, dropped junk sources
3. Follow-up prompt for 5 missing critical refs
4. Follow-up output received (Kiczales, Kabbedijk, Peltonen, Feature toggles, OPA)
5. Section II draft written together (4 paras + gap + 10 IEEE refs)
6. User reminder: theory IS the contribution, code is just proof
7. Context file created
8. Nguyen et al. [4] updated with MiSC-Cloud specifics from Gemini
9. Paper reading workflow set up (Semantic Scholar, arXiv, PDF downloads)
10. Full codebase explored (all 3 layers — Go middleware, Spring Boot backend, React frontend)
11. **AI jumped ahead and wrote full paper without user — user corrected: STEP BY STEP**
12. Q2 prompt given to user → pasted in Perplexity + Gemini
13. Q2 outputs analyzed — Nguyen full trajectory (5 papers), AOP mapping, gaps confirmed
14. Q2 analysis stored in q2-analysis.md, paper abstracts updated
15. [4] reference updated to ESEC/FSE 2019 with DOI
16. Context file updated — **CURRENT POSITION**
17. **NEXT**: Write/rewrite sections step by step WITH user

## What's Next
1. **Rewrite Section IV (Results)** — using ONLY verified metrics from q3-analysis.md
2. **Rewrite Section I (Introduction)** — remove wrong numbers from contributions list
3. **Rewrite Section V (Conclusion)** — honest trade-offs, future work
4. **Abstract LAST** — with verified numbers only
5. **Verify [10] reference** — need full citation
6. Paste into Overleaf, check page count

## Files in RP/
```
RP/
├── CONTEXT.md              ← THIS FILE (read first if context lost)
├── README.md               ← Folder structure guide
├── text.txt                ← AI-written full draft (NOT reviewed with user — reference only)
├── drafts/
│   ├── draft-v1.txt        ← MW member's initial paper draft (original)
│   ├── abstract.md         ← AI draft (NOT reviewed)
│   ├── section-I-introduction.md    ← AI draft (NOT reviewed)
│   ├── section-II-related-work.md   ← REVIEWED & APPROVED with user
│   ├── section-III-methodology.md   ← AI draft (NOT reviewed — use as reference)
│   ├── section-IV-results.md        ← AI draft (NOT reviewed — use as reference)
│   └── section-V-conclusion.md      ← AI draft (NOT reviewed — use as reference)
├── research-outputs/
│   ├── q1-related-work.md           ← Gemini output (comprehensive)
│   ├── q1-followup-missing-refs.md  ← 5 missing refs filled
│   ├── q2-methodology.md            ← Perplexity + Gemini outputs (raw)
│   ├── q2-analysis.md               ← Analysis of Q2 with actionable findings
│   └── q3-results.md                ← EMPTY (not started)
├── references/
│   ├── FRONTEND_TECHNICAL_BREAKDOWN.md  ← Internal team doc
│   └── PAPER_ABSTRACTS.md              ← All paper abstracts + 7 related papers
└── figures/
    ├── v_r_formula.png
    ├── resource_consumption.png
    ├── efficiency_gain.png
    └── results_table.png
```

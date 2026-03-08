# Q2 Analysis — Methodology Academic Precedent

> Rivin's analysis of Q2 outputs (Perplexity + Gemini). What matters for our paper.

---

## 1. THE NGUYEN/SONG RESEARCH GROUP — Our Closest Competitor

This is the most important finding. There isn't just ONE paper — there's a whole research trajectory from the same SINTEF group. We need to position against ALL of them:

### Paper Timeline:

| # | Paper | Venue | Year | Citations | Key Idea |
|---|-------|-------|------|-----------|----------|
| A | Song, Chauvel, Solberg — "Deep Customization Using **Intrusive** Microservices" | ICSE-NIER 2018 | 2018 | 15 | Intrusive approach: custom code uses callbacks to execute queries/commands inside the main service |
| B | Chauvel, Solberg — "Using **Intrusive** Microservices to Enable Deep Customization" | QUATIC 2018 | 2018 | 6 | More detail on intrusive approach. Custom code modifies source directly via callback injection |
| C | **Nguyen et al. — "MiSC-Cloud" (Non-intrusive)** | **ESEC/FSE 2019** | **2019** | **12** | **Non-intrusive: isolated microservices via authorized API calls. POC on eShopOnContainers** |
| D | Nordli et al. — "Event-Based Customization" | COORDINATION 2020 | 2020 | 6 | Adds event-based triggering via RabbitMQ to reduce synchronous API call overhead |
| E | Song, Nguyen, Chauvel — "From Intrusive to Non-Intrusive" (overview) | Dagstuhl/OASIcs 2020 | 2020 | — | Overview paper summarizing the full intrusive → non-intrusive journey |

### What MiSC-Cloud [C] ACTUALLY Does:
- Customization microservices are **isolated** from main product (non-intrusive)
- Invoked via **authorized API calls through API gateways**
- Uses **synchronous triggering** (direct API calls to customization services)
- POC on Microsoft's **eShopOnContainers** open-source app
- Achieves **tenant isolation** — each tenant's customization is independent

### What Event-Based [D] Adds:
- **Event Bus** (RabbitMQ) extended to check Tenant Manager before publishing
- Two triggering modes: **synchronous** (direct API) and **event-based** (async via events)
- Reduces API call overhead compared to MiSC-Cloud
- Supports **additive** customization (add data) and **flow-halting** customization (intercept + wait)
- Tenant isolation via RabbitMQ virtual hosts

### What NONE of Their Papers Do (OUR gaps):
1. **No validation layer at the network edge** — requests go straight to customization services. No sentinel middleware, no OPA, no V(R) function. Invalid requests still consume backend resources.
2. **No formalized execution modes** — they have "synchronous" and "event-based" triggering, but no BEFORE/AFTER/REPLACE semantics. The relationship between default and custom logic is not formalized.
3. **No fallback policies** — no USE_DEFAULT/FAIL/RETRY/SKIP. If a customization service fails, it's unclear what happens.
4. **No frontend delivery** — all their work is backend-focused. No manifest-driven UI composition.
5. **No single binding registry** — their Tenant Manager is backend-only. Our TABEPM drives middleware + backend + frontend.

### Impact on Our Paper:
- **Update [4] citation**: It's actually ESEC/FSE 2019 (ACM), NOT ESOCC. Much better venue. DOI: 10.1145/3338906.3340452
- **Optionally cite the event-based follow-up** [D] — shows they recognized the synchronous bottleneck but solved it with event bus, not edge validation
- **Strengthen differentiation in Section II**: We should be specific about what MiSC-Cloud lacks vs. what we provide

---

## 2. AOP ADVICE TYPE MAPPING — Strengthens Section III-C

The Gemini output correctly maps our execution modes to standard AOP advice types:

| Our Mode | AOP Advice Type | Behavior |
|----------|----------------|----------|
| BEFORE | Before Advice | Customization runs first; may short-circuit default |
| AFTER | After Returning Advice | Default runs first; customization processes result |
| REPLACE | Around Advice | Default never runs; customization takes full control |

**Why this matters**: It shows our modes aren't arbitrary — they're a **formalization of standard AOP primitives** applied to a new domain (multi-tenant method redirection). This grounds our contribution in established theory (Kiczales [7]) while showing the novel APPLICATION.

**Action**: Add one sentence in Section III-C connecting execution modes to AOP advice types. No new reference needed — already covered by Kiczales [7].

---

## 3. DYNAMIC MICRO-FRONTENDS — Potential New Reference

### IcETRAN 2024 Paper:
- **Title**: "Dynamic Micro-Frontends"
- **Venue**: 11th International Conference on Electrical, Electronic and Computing Engineering (IcETRAN), Nis, June 3-6, 2024
- **Focus**: Dynamic deployment of MFEs using web components, synchronized with microservices
- **Key concept**: "External repository" as map for UI orchestrator — route-to-application mapping, asset locations, rendering position metadata
- **Peer-reviewed**: YES (conference proceedings)
- **Limitation for us**: Uses a **global** config repository, NOT per-tenant. No multi-tenant awareness.

### "Dynamic Micro-Frontend Architectures for Multi-Tenant Web Application" (ResearchGate, April 2025):
- **Directly relevant** — MFE + multi-tenant in the title
- **Status**: ResearchGate upload only. Cannot verify peer-review status.
- **Decision**: Too risky to cite. Cannot confirm venue or peer-review. Skip for now.

### Decision:
The IcETRAN 2024 paper could replace or supplement our [10] (fintech MFE) reference. It's more directly about dynamic composition. But our [10] is already about MFE in production. **Keep [10], optionally add IcETRAN as [11] only if we need another reference.** For 6-page IEEE, 10 refs is already good.

---

## 4. OPA / SHIFT-LEFT — Confirms Our Gap Claim

Both outputs confirm:
- **Standard OPA use** = security/RBAC/ABAC at API gateways (Mao et al. [5])
- **Standard shift-left** = CI/CD config validation (DevSecOps)
- **Our use** = **runtime customization entitlement validation at the network edge**

Nobody does this. The gap is real. No action needed — Section II already captures this correctly.

---

## 5. CENTRAL BINDING TABLE — Confirms Novelty

Both outputs reference:
- **Tenant Managers** in microservices architectures (storing endpoint registrations)
- **OVM-modeled SaaS** (variability models in databases)
- **Service meshes** (Envoy/Istio for routing)

**Key differentiation**: All existing registries are **single-layer** (backend only, or routing only). Our TABEPM is **cross-layer** — the same table drives middleware validation, backend AOP resolution, AND frontend manifest composition. Both outputs confirm no one else does this.

---

## 6. MANIFEST-DRIVEN FRONTEND — Confirms Novelty

Both outputs reference:
- Dynamic Micro-Frontends with external repository [IcETRAN 2024]
- Module Federation for runtime composition
- Micro-frontend portals (Zalando engineering blog — not academic)

**Key differentiation**: Existing work uses **global** config repositories for all users. We use **per-tenant** manifests driven by the binding registry. Zero hardcoded URLs. This is confirmed novel.

---

## SUMMARY: What Changes in Our Paper

| Action | Section | Detail |
|--------|---------|--------|
| **Update [4] citation** | II, References | Change venue to ESEC/FSE 2019 (ACM). Add DOI: 10.1145/3338906.3340452 |
| **Add AOP advice mapping** | III-C | One sentence: "These modes correspond to Before, After Returning, and Around advice types in AOP terminology [7]" |
| **Optionally cite event-based paper** | II-Para1 | Could add: "Nordli et al. [X] extend MiSC-Cloud with event-based triggering but still lack edge validation" — but this would be ref [11] and may not be worth the space |
| **No other changes needed** | — | Our positioning is confirmed correct by both AI tools |

---

## NEW/UPDATED REFERENCES FROM Q2

### Updated:
**[4]** P. H. Nguyen, H. Song, F. Chauvel, R. Muller, S. Boyar, and E. Levin, "Using microservices for non-intrusive customization of multi-tenant SaaS," in *Proc. 27th ACM Joint Meeting Eur. Softw. Eng. Conf. Symp. Found. Softw. Eng. (ESEC/FSE)*, 2019, pp. 905–915, doi: 10.1145/3338906.3340452.

### Optional new (if space permits):
**[11]** E. T. Nordli, P. H. Nguyen, F. Chauvel, and H. Song, "Event-based customization of multi-tenant SaaS using microservices," in *Proc. Int. Conf. Coordination Models Languages (COORDINATION)*, Lecture Notes in Computer Science, 2020, doi: 10.1007/978-3-030-50029-0_11.

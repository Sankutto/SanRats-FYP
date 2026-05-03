# Paper Abstracts & Key Details
> Collected via Semantic Scholar API + arXiv + web search. For paywalled papers, download PDFs to this folder.
> Last updated: Q2 analysis complete

---

## CURRENT REFERENCES (in our paper)

### [1] Chong & Carraro (2006) — SaaS Maturity Model
- **Source**: Microsoft technical report (not peer-reviewed)
- **Status**: No abstract available (grey literature). Key contribution: 4-level SaaS maturity model where Level 4 = shared-instance multi-tenancy.

### [2] Bezemer & Zaidman (2010) — Multi-tenant SaaS Maintenance
- **Title**: Multi-tenant SaaS applications: Maintenance dream or nightmare?
- **Venue**: IWPSE-EVOL '10 (ACM)
- **Citations**: 249
- **Status**: Paywalled. Need PDF download.
- **Key claim we cite**: Variability management is the primary driver of long-term complexity; maintenance overhead grows proportionally with tenant count.

### [3] Kabbedijk & Jansen (2011) — Variability Patterns
- **Title**: Variability in Multi-tenant Environments: Architectural Design Patterns from Industry
- **Venue**: ICSOB, LNCS 6999
- **DOI**: 10.1007/978-3-642-21544-5_13
- **Status**: Paywalled. Need PDF download.
- **Key claim we cite**: Distinguishes configuration-time vs runtime customization mechanisms.

### [4] Nguyen et al. (2019) — MiSC-Cloud ⭐ CLOSEST COMPETITOR
- **Title**: Using microservices for non-intrusive customization of multi-tenant SaaS
- **Venue**: ESEC/FSE 2019 (ACM) — TOP-TIER venue
- **DOI**: 10.1145/3338906.3340452
- **Citations**: 12
- **Authors**: P. H. Nguyen, H. Song, F. Chauvel, R. Muller, S. Boyar, E. Levin (SINTEF, Oslo)
- **Abstract**: "Enterprise software vendors often need to support their customer companies to customize the enterprise software products deployed on-premises of customers. But when software vendors are migrating their products to cloud-based SaaS, deep customization that used to be done on-premises is not applicable to the cloud-based multi-tenant context in which all tenants share the same SaaS. This paper proposes a Microservices-based non-intrusive Customization framework for multi-tenant Cloud-based SaaS, called MiSC-Cloud. Non-intrusive deep customization means that the microservices for customization of each tenant are isolated from the main software product and other microservices for customization of other tenants. MiSC-Cloud makes deep customization possible via authorized API calls through API gateways to the APIs of the customization microservices and the APIs of the main software product."
- **POC**: Microsoft eShopOnContainers
- **What MiSC-Cloud does**: Isolated customization microservices invoked via authorized API calls through API gateways
- **What MiSC-Cloud does NOT do**: (1) No validation at edge — requests go straight to services, (2) No execution modes — binary invoke/don't-invoke, (3) No fallback policies, (4) No frontend delivery, (5) No single cross-layer binding registry
- **Key claim we cite**: Non-intrusive framework with synchronous API calls. Limitations: synchronous bottleneck, requires pre-exposed API, no validation layer.

### [5] Mao, Ma, Li (2025) — OPA Multi-tenant Gateway
- **Title**: Research on API Security Gateway and Data Access Control Model for Multi-Tenant Full-Stack Systems
- **Venue**: Preprints, 2025
- **Key claim we cite**: OPA integration processing 14M daily calls with five-layer security policy chain. Focus is identity-based (RBAC/ABAC), NOT customization entitlements.

### [6] Bálint & Püspök (2018) — OPA Evaluation
- **Title**: Evaluation of the Open Policy Agent
- **Venue**: MaCS 2018
- **Key claim we cite**: OPA and Rego as standard for declarative, version-controlled authorization policies.

### [7] Kiczales et al. (1997) — AOP Seminal Paper
- **Title**: Aspect-Oriented Programming
- **Venue**: ECOOP 1997, LNCS 1241
- **DOI**: 10.1007/3-540-63089-9_21
- **Citations**: 5000+ (seminal)
- **Key claim we cite**: AOP separates cross-cutting concerns from core logic. Our BEFORE/AFTER/REPLACE modes correspond to standard Before/After Returning/Around advice types.

### [8] Mahdavi-Hezaveh et al. (2021) — Feature Toggles
- **Title**: Software Development with Feature Toggles: Practices Used by Practitioners
- **Venue**: Empirical Software Engineering, Vol. 26
- **DOI**: 10.1007/s10664-020-09901-z
- **Citations**: 35
- **Open Access**: https://arxiv.org/abs/1907.06157
- **Abstract**: Empirical study of 99 grey literature artifacts + 10 papers + surveys from 38 companies. Identified 17 practices across 4 categories (management, initialization, implementation, clean-up).
- **Key claim we cite**: Toggle maintenance overhead scales with feature count. Creates code complexity, dead code, system failures.

### [9] Peltonen, Mezzalira, Taibi (2021) — Micro-Frontend Survey
- **Title**: Motivations, Benefits, and Issues for Adopting Micro-Frontends: A Multivocal Literature Review
- **Venue**: Information and Software Technology, Vol. 136
- **DOI**: 10.1016/j.infsof.2021.106571
- **Citations**: 67
- **Open Access**: https://arxiv.org/abs/2007.00293
- **Abstract**: Analyzed 43 sources. MFEs split monolithic frontends into independent micro-apps. Benefits: scaling development, cross-functional teams. Issues: payload size, code duplication, coupling, monitoring.
- **Key claim we cite**: MFEs decompose UIs into independently deployable units. Issues with payload size and coupling.

### [10] Fintech MFE Case Study (2024)
- **Title**: Scaling Secure Fintech Applications with Micro Frontends: A Case Study in Regulated Environments
- **Venue**: IEEE Access, 2024
- **Status**: Need to verify full citation.
- **Key claim we cite**: Performance improvements from federated MFE adoption in regulated environments.

---

## RELATED PAPERS NOT IN OUR REFERENCES (but important for context)

### Nguyen/Song Research Group — Full Trajectory:

**[A] Song, Chauvel, Solberg (2018) — Intrusive Microservices (ICSE-NIER)**
- **Title**: Deep Customization of Multi-tenant SaaS Using Intrusive Microservices
- **Venue**: ICSE-NIER 2018 (IEEE/ACM)
- **DOI**: 10.1145/3183399.3183407
- **Citations**: 15
- **Open Access**: https://sintef.brage.unit.no/sintef-xmlui/bitstream/11250/2588677/4/documentRev364970.pdf
- **Key idea**: "Intrusive" approach — custom code uses callback code to execute queries/commands inside main service. Custom code has same power as original but is isolated in separate container.
- **Relevance to us**: Predecessor to MiSC-Cloud. Shows the evolution from intrusive → non-intrusive → (our work) formalized extension framework.

**[B] Chauvel, Solberg (2018) — Intrusive Microservices (QUATIC)**
- **Title**: Using Intrusive Microservices to Enable Deep Customization of Multi-Tenant SaaS
- **Venue**: QUATIC 2018
- **DOI**: 10.1109/QUATIC.2018.00015
- **Citations**: 6
- **Open Access**: https://sintef.brage.unit.no/sintef-xmlui/bitstream/11250/2586190/4/Using_Intrusive_Microservices_to_Enable_Deep_Customization_of_Multi_Tenant_SaaS.pdf
- **Key idea**: More detail on intrusive approach. Custom code directly modifies via callback injection.

**[D] Nordli, Nguyen, Chauvel, Song (2020) — Event-Based Customization**
- **Title**: Event-Based Customization of Multi-tenant SaaS Using Microservices
- **Venue**: COORDINATION 2020 (Springer LNCS)
- **DOI**: 10.1007/978-3-030-50029-0_11
- **Citations**: 6
- **Open Access**: https://pmc.ncbi.nlm.nih.gov/articles/PMC7282834/
- **Abstract**: "In this paper, we present an event-based approach in a non-intrusive customization framework that can enable customization for multi-tenant SaaS and address the problem of too many API calls to the main software product."
- **Key details**:
  - Adds **event-based triggering** via RabbitMQ to reduce synchronous overhead
  - Two modes: **synchronous** (direct API) and **event-based** (async)
  - **Tenant Manager** registry stores event registrations + customization endpoints
  - Supports **additive** (add data) and **flow-halting** (intercept + wait) customization
  - **Limitation**: Requires main product to already use event-driven architecture
- **Relevance to us**: They recognized the synchronous bottleneck (same problem we address) but solved with event bus, not edge validation. Still no formalized execution modes, no fallback policies, no frontend.

**[E] Song, Nguyen, Chauvel (2020) — Overview (Dagstuhl/OASIcs)**
- **Title**: Using Microservices to Customize Multi-Tenant SaaS: From Intrusive to Non-Intrusive
- **Venue**: Joint Post-proceedings, Microservices 2017/2019, OASIcs Vol. 78
- **Key idea**: Overview paper summarizing entire intrusive → non-intrusive journey. Design principles for microservice-based customization.

### Dynamic Micro-Frontend Papers:

**[F] IcETRAN 2024 — Dynamic Micro-Frontends**
- **Title**: Dynamic Micro-Frontends
- **Venue**: 11th International Conference on Electrical, Electronic and Computing Engineering (IcETRAN), Nis, June 3-6, 2024
- **Peer-reviewed**: YES (conference proceedings)
- **Key idea**: External repository as map for UI orchestrator. Route-to-application mapping, asset locations, rendering metadata. Uses web components for client-side rendering.
- **Limitation**: Global config repository, NOT per-tenant. No multi-tenant awareness.
- **Relevance to us**: Closest work to our manifest-driven approach, but lacks per-tenant isolation.

**[G] ResearchGate April 2025 — Dynamic MFE for Multi-Tenant**
- **Title**: Dynamic Micro-Frontend Architectures for Enhancing Scalability and Performance in Multi-Tenant Web Application
- **Venue**: ResearchGate only — CANNOT VERIFY peer-review
- **Status**: Too risky to cite. Skip.

---

## How to Add Full Papers

For papers marked "Need PDF download":
1. Go to your university library portal
2. Search the paper title
3. Download the PDF
4. Save to `RP/references/` as `[ref-number]-lastname.pdf` (e.g., `02-bezemer.pdf`)
5. I can then read the full PDF and extract what we need

**Open access papers you can download now:**
- [8] Feature toggles: https://arxiv.org/abs/1907.06157
- [9] Micro-frontends: https://arxiv.org/abs/2007.00293
- [A] Intrusive microservices: https://sintef.brage.unit.no/sintef-xmlui/bitstream/11250/2588677/4/documentRev364970.pdf
- [B] Intrusive microservices (QUATIC): https://sintef.brage.unit.no/sintef-xmlui/bitstream/11250/2586190/4/
- [D] Event-based customization: https://pmc.ncbi.nlm.nih.gov/articles/PMC7282834/

# Changes Made After AI Deep Review

## Context
Ran two AI review prompts (theoretical rigor + full IEEE review). The review was harsh but ~80% valid. However, most suggestions assumed journal-length treatment (TLA+ proofs, 100-tenant eval, formal interference analysis) — unrealistic for a 6-page IEEE conference paper. Triaged to 6 targeted fixes that address the most likely real-reviewer objections without blowing the page budget.

---

## Changes

### 1. Defined 'n' in O(n) cost model
**Section:** III.B (Edge-Level Validation), after Eq. 1
**Added:** "where n is the number of services in the downstream call chain."
**Why:** The paper used O(n) in multiple places (Table 1, abstract, contributions) but never explicitly defined what n represents. A reviewer would flag this as undefined variable.

### 2. Tightened V(R) sufficiency scope
**Section:** III.B (Formal Validation Function)
**Changed:** "jointly sufficient for customization entitlement validation (Fig. 2): any invalid..."
**To:** "jointly sufficient for customization entitlement validation---that is, determining whether a specific tenant may activate a specific behavioral override on a given endpoint at a given system version (Fig. 2). Any invalid..."
**Why:** The AI review attacked the "jointly sufficient" claim as circular. It's not circular, but it was vague. The em-dash clause now precisely defines what "entitlement" means, making the scope explicit. The paper already excluded quotas/rate-limiting/RBAC in the next sentence — this just tightens the entry point of the argument.

### 3. Added uniqueness constraint (kills ordering critique)
**Section:** III.C (Three Execution Modes)
**Added:** "The binding table enforces a uniqueness constraint on the combination of tenant identifier and extension point key, ensuring that at most one customization binds to any extension point per tenant, which eliminates execution ordering ambiguity."
**Why:** The AI review flagged: "If C1 and C2 both BEFORE on the same extension point, what executes first?" This is a valid concern — but it doesn't apply because the binding table schema uses (tenant_id, extension_key) as a unique key. One sentence eliminates the entire class of ordering/interference critiques.

### 4. Fixed REPLACE/Around advice precision
**Section:** III.C (Three Execution Modes)
**Changed:** "delegating full responsibility to the customization (Around advice)"
**To:** "delegating full responsibility to the customization service (a specialization of Around advice that unconditionally skips the default method)"
**Why:** Standard AOP Around advice includes proceed() to optionally call the base method. Our REPLACE never proceeds — it's a total override. The AI review correctly noted this mismatch. The fix acknowledges it's a specialization, not a standard Around, which is technically precise.

### 5. Moved novelty statement to Introduction
**Section:** I (Introduction), before contributions list
**Added:** "While OPA, AOP, and Module Federation each exist independently, no prior work integrates them through a single metadata source that coordinates customization validation, execution, and delivery across all three architectural layers."
**Why:** This sentence previously only appeared in the Conclusion (Section V). The AI review flagged that the binding table is just a registry pattern (true). The novelty is the cross-layer integration — saying this upfront in the Introduction makes the contribution immediately clear to reviewers, rather than making them wait until page 6 to understand the positioning.

### 6. Strengthened Threats to Validity
**Section:** IV.D (Threats to Validity)
**Added:** "The evaluation demonstrates architectural feasibility and functional correctness; production-scale validation under heterogeneous tenant workloads, including tail-latency analysis and capacity curve characterization, is required to substantiate the scalability claims and is planned as future work."
**Why:** The AI review hammered the 3-tenant evaluation as insufficient. It's a valid concern but expanding to 50+ tenants isn't feasible pre-submission. This sentence explicitly acknowledges the limitation and names specific future validation steps (heterogeneous workloads, tail-latency, capacity curves), showing the authors are aware of the gap rather than ignoring it.

---

## What We Deliberately Did NOT Change

| AI Suggestion | Why Ignored |
|---|---|
| TLA+/CTL formal proofs of V(R) | This is a systems paper, not a formal methods paper. Informal sufficiency arguments are standard at IEEE systems conferences. |
| 50-100 tenant evaluation | Requires production infrastructure. Already acknowledged as future work. |
| User role (U_id) in entitlement check A | V(R) scopes to customization entitlement, not identity/RBAC. Authentication is handled by the gateway — separate architectural concern. |
| Capacity curves C(p) | Needs load testing at scale. Acknowledged in strengthened Threats. |
| Tail latency percentiles (P99) | Same — acknowledged in Threats as future work. |
| McCabe Cyclomatic Complexity | Nice-to-have metric alongside conditional counts. Paper already mentions it in Threats as future work. |
| Formal interference analysis | Eliminated by the uniqueness constraint (change #3). Only one binding per tenant per extension point. |
| Operational semantics / transition rules | Overkill for conference paper format. |
| Full security model (IDOR, RBAC in V(R)) | Separate paper entirely. Out of scope for architectural contribution. |
| Distributed sync overhead of binding table | Valid at production scale but not relevant to architectural feasibility demonstration. |
| Provenance logging / audit trails | Operational concern, not an architectural contribution claim. |
| "Circular reasoning" in sufficiency argument | Not actually circular — it was informal. Fixed by tightening scope (change #2). |

---

## Space Impact
~130 words added total (~0.15 columns). Paper remains within 6-page IEEE limit.

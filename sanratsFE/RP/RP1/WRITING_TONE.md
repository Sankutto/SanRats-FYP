# Writing Tone Guide — SanRats Paper
> Follow these rules for every sentence. Based on IEEE CS conventions and top SE papers (ESEC/FSE, ICSE, IST).

---

## 1. VOICE

**Default: Active voice. Use "we" for our contributions.**
- GOOD: "We propose an architecture that..."
- GOOD: "The middleware rejects invalid requests at the edge."
- BAD: "An architecture is proposed that..."
- BAD: "Invalid requests are rejected at the edge by the middleware."

**Passive is OK for methods/setup descriptions:**
- OK: "Metrics were collected under a simulated load of 10,000 RPS."
- OK: "Each binding record is stored in a PostgreSQL table."

**Rule of thumb:** Active for claims and contributions. Passive for describing how things work when the actor doesn't matter.

## 2. HEDGING — Be confident but not arrogant

**For OUR results — state directly, no hedging:**
- GOOD: "The middleware reduces latency by 97% for invalid requests."
- BAD: "The middleware appears to reduce latency by approximately 97%."

**For claims about existing work — hedge appropriately:**
- GOOD: "Existing implementations typically rely on build-time configuration."
- GOOD: "This approach can create performance bottlenecks at scale."
- BAD: "Existing implementations always rely on build-time configuration." (too absolute)

**For generalization / implications — use measured language:**
- GOOD: "These results suggest that edge-level validation is effective for..."
- GOOD: "The architecture demonstrates that a single binding table can drive..."
- BAD: "This proves that our approach is superior to all alternatives."

## 3. SENTENCE STRUCTURE

**Short and direct. One idea per sentence.**
- GOOD: "The binding table maps tenants to extension points. Each record stores the customization service endpoint, execution mode, and fallback policy."
- BAD: "The binding table, which is implemented in PostgreSQL and serves as the single source of truth for the entire system, maps tenants to their respective extension points along with the customization service endpoint URLs, execution modes, and fallback policies that determine system behavior."

**Lead with the point, not the context:**
- GOOD: "The middleware performs three validation checks before forwarding a request."
- BAD: "In order to ensure that invalid requests do not reach the backend services and consume unnecessary compute resources, the middleware performs three validation checks."

## 4. CITATIONS — Integrate naturally

**Weave citations into the sentence, don't tack them on:**
- GOOD: "Bezemer and Zaidman [2] identify variability management as the primary driver of complexity."
- GOOD: "Policy-as-code engines such as OPA [6] enable declarative authorization."
- BAD: "Variability management is the primary driver of complexity [2]." (orphaned citation — who says this?)

**For multiple citations supporting one claim:**
- GOOD: "Multi-tenant architectures face well-documented maintenance challenges [2], [3]."

## 5. NUMBERS AND METRICS

**Be specific. State the number, then the meaning:**
- GOOD: "Latency dropped from 180 ms to 5.4 ms, a 97% reduction."
- BAD: "Latency was significantly reduced."
- BAD: "We achieved approximately a 97% reduction in latency."

**For comparisons, state both values:**
- GOOD: "The traditional architecture required 42 conditional blocks; the proposed architecture requires zero."
- BAD: "Conditional blocks were eliminated."

## 6. PARAGRAPH STRUCTURE

**Every paragraph follows: Claim → Evidence → Implication.**

Example:
> The middleware rejects invalid requests at the network edge, recovering downstream compute resources. [CLAIM] Under a load of 10,000 RPS, average rejection latency decreased from 180 ms to 5.4 ms. [EVIDENCE] This enables the backend to dedicate its full capacity to valid customization execution. [IMPLICATION]

## 7. WORDS TO AVOID

| Avoid | Use instead |
|-------|-------------|
| utilize | use |
| leverage | use / apply |
| novel (overuse) | use once in intro, then stop |
| significant (without numbers) | state the actual number |
| robust | describe what makes it reliable |
| paradigm | approach / pattern |
| holistic | across all layers / end-to-end |
| facilitate | enable / allow |
| methodology (as a synonym for "method") | approach / method |

## 8. NAMING CONVENTIONS (SanRats paper)

| Concept | Call it |
|---------|--------|
| The overall framework | **SanRats architecture** (or "the proposed architecture") |
| The PostgreSQL table | **the binding table** |
| The Go gateway | **the middleware** |
| The Spring Boot AOP system | **the backend extension framework** |
| The React manifest system | **the frontend delivery layer** (or just "the frontend") |
| OPA/Rego | call it by name — "OPA" / "Rego policies" |
| @ExtensionPoint | call it by name — "the @ExtensionPoint annotation" |
| BEFORE/AFTER/REPLACE | call them "execution modes" |
| USE_DEFAULT/FAIL/RETRY/SKIP | call them "fallback policies" |
| The lifecycle | "Define, Validate, Execute, Deliver" — no acronym |

**One rule: if a reviewer would need to look up what a term means, don't use it. Describe it plainly instead.**

## 9. REFERENCE STYLE

Examples from our paper:
- "Kiczales et al. [7] introduced AOP as a mechanism for separating cross-cutting concerns."
- "Feature toggle systems [8] manage variability but introduce maintenance overhead."
- "The SanRats architecture addresses the gap identified in Section II by..."

## 10. RESULTS REPORTING (from Q3 + IEEE conventions)

**Tables are primary. Text interprets, doesn't repeat.**
- Put all numbers in the table. In the text, explain WHY the number matters.
- GOOD: "Table I shows a 97% latency reduction for invalid requests. This gain arises because the middleware rejects at a cached O(1) lookup, bypassing the entire backend call chain."
- BAD: "As shown in Table I, latency dropped from 180ms to 5.4ms, which is a 97% reduction, meaning it went from 180ms down to 5.4ms."

**State baselines clearly:**
- Always say what "traditional" means: "a standard architecture where validation occurs at the business logic layer"
- State the test conditions: tenant count, RPS, hardware (if relevant)

**Three dimensions to cover (standard in literature):**
1. Infrastructure efficiency — CPU, DB connections, invocations
2. Code quality — conditional blocks, LoC (we use conditional blocks — valid and more granular)
3. Performance — latency, bundle size, throughput

**Where our results sit vs literature:**
- Latency: 97% vs typical 51-73% → we're significantly above average
- Bundle: 69% vs typical 20-33% → we're significantly above average
- Conditionals: 100% elimination vs ~50% → we're significantly above average
- CPU/DB: 31% → competitive, middle of range

## 11. FIGURES AND TABLES

- Captions go BELOW figures, ABOVE tables (IEEE convention)
- Table headers: bold, with units
- Reference figures/tables in text: "Fig. 1 shows..." or "Table I summarizes..."
- Use Roman numerals for tables: Table I, Table II
- Keep figures simple — UML for architecture, bar charts for comparisons

## 12. ABSTRACT RULES

- 150-250 words, one paragraph
- No citations, no abbreviations on first use
- Structure: Problem → Approach → Key results → Impact
- State novelty first
- Include 2-3 specific numbers

## 13. TONE SUMMARY

Write like you're explaining your system to a smart colleague who hasn't seen it before. Be precise, be direct, don't show off. Let the results speak.

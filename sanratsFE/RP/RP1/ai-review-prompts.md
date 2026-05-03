# AI Review Prompts for RP1

Use these prompts with deep-reasoning AI models (Claude Opus, GPT-4o, Gemini Ultra, DeepSeek R1) for critical review of the paper before IEEE submission. Paste the full paper.tex content after each prompt.

---

## Prompt 1: Theoretical Rigor & Formalization Review

```
You are an IEEE conference program committee reviewer specializing in software architecture and formal methods. I am submitting the following paper to an IEEE conference. Perform a critical review focused exclusively on the theoretical and formal aspects:

1. **Validation Function V(R)**: Examine the formal validation function V(R) = A(T_id, C_id) ∧ M(C_id, E_p) ∧ K(C_id, V_s). Is the claim that these three predicates are "jointly sufficient" defensible? Are there edge cases or additional predicates that should be considered (e.g., temporal validity, resource quotas, ordering constraints)? Is the sufficiency argument rigorous enough for an IEEE audience?

2. **Complexity Claims**: The paper claims O(n) → O(1) reduction for edge validation and O(n) → O(1) shell complexity. Are these characterizations formally sound? Is the cost model C_trad = Σt_i oversimplified? What assumptions are being made that should be stated explicitly?

3. **Execution Mode Formalization**: The three modes (BEFORE, AFTER, REPLACE) are mapped to AOP advice types. Is this mapping formally precise? Are there composition semantics missing — e.g., what happens when multiple tenants have BEFORE bindings on the same extension point? Is the execution order defined?

4. **Novelty Claims**: The paper claims novelty in "runtime resolution via binding table" rather than in the AOP advice types themselves. Is this distinction meaningful and defensible? Would a reviewer find this a genuine contribution or incremental engineering?

5. **Sufficiency of Evaluation**: The proof-of-concept uses 3 tenants. Is the empirical evidence sufficient to support the architectural claims? What additional evaluation would strengthen the theoretical arguments?

Be harsh. Point out any hand-waving, circular reasoning, or claims that lack formal justification. Suggest specific improvements with concrete rewording where needed.

Here is the paper:
[PASTE paper.tex CONTENT HERE]
```

---

## Prompt 2: Full IEEE Conference Review (Structured)

```
Act as three independent IEEE conference reviewers (Reviewer A: software architecture expert, Reviewer B: cloud/SaaS systems researcher, Reviewer C: formal methods/PL researcher). Each reviewer should independently evaluate this paper and provide:

**For each reviewer, provide:**
- Overall recommendation: Strong Accept / Accept / Weak Accept / Borderline / Weak Reject / Reject / Strong Reject
- Confidence: High / Medium / Low
- Summary (2-3 sentences)
- Strengths (bulleted)
- Weaknesses (bulleted, be specific)
- Questions for Authors (things that need clarification)
- Minor Issues (grammar, formatting, citation style)
- Suggested Improvements (concrete, actionable)

**After all three reviews, provide:**
- A meta-review summarizing consensus and disagreements
- The 3 most critical changes needed before submission
- An honest assessment: is this paper ready for IEEE submission as-is?

Here is the paper:
[PASTE paper.tex CONTENT HERE]
```

---

## Prompt 3: Related Work Gap Analysis

```
You are a researcher specializing in multi-tenant SaaS architectures, aspect-oriented programming, and software product line engineering. Review the Related Work section of this IEEE conference paper and answer:

1. **Missing key references**: Are there seminal or highly-cited works in multi-tenancy, AOP-based extensibility, or micro-frontend architecture that are conspicuously absent? Specifically check for:
   - Aulbach et al. (2008) on multi-tenant database schemas
   - Sun et al. / Espadas et al. on SaaS resource optimization
   - Any ICSE/FSE/ASE papers on runtime customization from 2020-2025
   - OSGi / Eclipse plugin model literature if relevant

2. **Citation quality**: Are any references too weak (preprints, blog posts, tech reports) for an IEEE venue? Should any be replaced with peer-reviewed alternatives?

3. **Positioning gaps**: Does the Related Work clearly establish what gap exists and why prior work doesn't fill it? Is the transition from "what exists" to "what's missing" logically airtight?

4. **Fairness**: Is the paper fair to the works it cites, or does it strawman any of them to make the contribution look larger?

5. **Recency**: Is the literature coverage up-to-date enough for a 2025/2026 submission?

Provide specific citation suggestions with full bibliographic details where possible.

Here is the paper:
[PASTE paper.tex CONTENT HERE]
```

---

## Prompt 4: Methodology & Evaluation Critique

```
You are a systems researcher who reviews papers on software architecture evaluation. Critically assess the methodology and evaluation sections of this paper:

1. **Experimental Design**: Is the comparison between "traditional" and "proposed" fair? What confounding variables exist? Is the baseline representative of real-world multi-tenant implementations or a strawman?

2. **Metrics Selection**: The paper uses conditional count, bundle size, and TTFB. Are these the right metrics? What's missing? (e.g., McCabe cyclomatic complexity, coupling metrics, deployment frequency, defect density, cognitive complexity)

3. **Scale Concerns**: 3 tenants, 5 widgets. Is this sufficient for any credible claim? What minimum scale would make the evaluation convincing? What experiments would you add?

4. **Reproducibility**: Could another researcher reproduce these results? What information is missing?

5. **Threats to Validity**: Are the stated threats comprehensive, or are there unstated threats? Is the O(1) vs O(n) claim empirically validated or just theoretically argued?

6. **Statistical Rigor**: Are any statistical methods needed? Should there be variance/confidence intervals on the measurements?

Suggest 3-5 concrete additions or changes to the evaluation that would significantly strengthen the paper within the 6-page IEEE limit.

Here is the paper:
[PASTE paper.tex CONTENT HERE]
```

---

## Prompt 5: Writing Quality & IEEE Formatting

```
You are a technical writing editor with expertise in IEEE conference paper conventions. Review this paper for:

1. **Structure**: Does it follow IEEE conference conventions? Is anything out of order or missing (e.g., formal problem statement)?

2. **Abstract quality**: Does the abstract stand alone? Does it contain specific, quantified results? Is it the right length for a 6-page IEEE paper (150-250 words)?

3. **Claim-evidence alignment**: For every major claim in the paper, is there corresponding evidence? Flag any unsupported claims.

4. **Passive voice overuse**: IEEE allows passive voice but active is preferred. Flag sentences that should be rewritten.

5. **Jargon and clarity**: Would a software engineering researcher outside this specific subfield understand the paper? Flag unclear terminology.

6. **Figure and table quality**: Are the TikZ figures publication-ready? Are table captions and labels IEEE-compliant?

7. **Reference formatting**: Are all references in correct IEEE style? Any incomplete entries?

Provide line-level suggestions where possible.

Here is the paper:
[PASTE paper.tex CONTENT HERE]
```

---

## How to Use These Prompts

1. Copy the full content of `drafts/paper.tex` (not the PDF)
2. Paste it after each prompt where indicated
3. Use **Prompt 1** first — this is the most critical for theoretical soundness
4. Use **Prompt 2** for an overall submission-readiness check
5. Use **Prompts 3-5** to drill into specific areas
6. Consolidate feedback and prioritize changes that appear across multiple reviews

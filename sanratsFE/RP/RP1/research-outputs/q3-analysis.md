# Q3 Analysis — Results Validation (CORRECTED)

> Re-verified March 2026. Replaces original q3-analysis with corrected metrics.

---

## VERDICT: Architecture is strong. Some original numbers were wrong.

### What holds up

| Metric | Our Result | Literature Range | Assessment |
|--------|-----------|-----------------|------------|
| Frontend conditionals | 28 -> 0 (100%) | Not typically measured | CONFIRMED -- novel metric |
| Backend dispatch blocks | 5 (15 branches) -> 0 | ~50% reduction via annotations typical | CONFIRMED -- total elimination |
| Hardcoded webpack remotes | 5 -> 0 (100%) | Build-time coupling in most MFE | CONFIRMED -- novel |
| Shell complexity | O(n) -> O(1) | Feature flags scale O(n) [8] | CONFIRMED -- architectural |
| Zero-rebuild onboarding | Yes | Most systems require rebuild | CONFIRMED -- architectural |

### What was corrected

| Original Claim | Corrected Value | Why |
|---------------|----------------|-----|
| 42 backend conditionals | **5 blocks / 15 branches / 21 grep lines** | 42 not reproducible from baseline repo |
| 69% bundle reduction | **Dynamic is 6-12% BIGGER at 3 tenants** | Original mixed dev raw vs prod gzip |
| CPU 78->54% (31%) | **DROPPED** | Never load-tested (PRESENTATION_POINTS.md: "Pending") |
| DB 450->310 (31%) | **DROPPED** | Never load-tested |
| Backend invocations 30% | **DROPPED** | No load test data |

### What needs re-verification (Docker dependent)

| Metric | Original Claim | Status |
|--------|---------------|--------|
| Latency (invalid req) | 180->5.4ms (97%) | Plausible but not re-measured |
| Latency (valid req) | 185->195ms (+5.4%) | Plausible but not re-measured |

---

## VERIFIED TABLE FOR PAPER (Table I)

| Metric | Traditional | Proposed | Change |
|--------|------------|----------|--------|
| Frontend tenant conditionals | 28 | 0 | -100% |
| Backend tenant-dispatch blocks | 5 (15 branches) | 0 (5 @ExtensionPoint) | -100% |
| Hardcoded webpack remotes | 5 | 0 | -100% |
| Build required for new tenant | Yes | No | Eliminated |
| Shell complexity growth | O(n) | O(1) | Constant |
| Shell bundle (prod gzip) | 122 KB | 142.5 KB | +17% |
| Per-remote bundle (prod gzip) | ~15 KB | ~11 KB | -27% |
| TTFB overhead | 7 ms | 180 ms | +173 ms |

---

## KEY COMPARABLES (updated)

### Conditional Elimination:
- **Literature**: ~50% conditional reduction via annotations is typical
- **Our 100%**: Total elimination is rare. Frame as: "annotation-driven extension points and manifest-driven composition achieve complete decoupling"
- **Blueprint (SOSP '23)**: 5-7x LoC reduction via "wiring specs" -- comparable philosophy
- Using "conditional blocks" as a metric is valid and more granular than LoC

### Bundle Size (REFRAMED):
- Not a raw size improvement at 3 tenants (dynamic is slightly bigger)
- The contribution is **architectural**: O(1) shell complexity, zero hardcoded references, no rebuild
- At scale (100+ tenants), traditional shell grows with O(n) conditionals + webpack refs
- Per-remote bundles are 27% smaller in dynamic architecture

### Latency Trade-off:
- Shell TTFB increases from 7ms to 180ms (manifest fetch overhead)
- This is the cost of runtime composition -- acknowledged as trade-off
- Cached subsequent loads: 5-10 ms (negligible)

---

## NARRATIVE STRATEGY FOR SECTION IV

The paper's strength is the **architectural contribution**, not performance gains:

1. **Code quality** (primary claim): 28 FE + 15 BE tenant-specific branches -> 0. Verifiable by grep.
2. **Architectural decoupling**: No rebuild. O(1) complexity. Single binding table drives all layers.
3. **Trade-offs** (honest): Shell is 20 KB larger. Initial TTFB has ~170ms overhead. These are costs of runtime composition.
4. **Scalability projection** (labeled as projection, not measurement): At 100 tenants, traditional grows O(n); dynamic stays constant.

Do NOT report CPU, DB, or backend invocation metrics. They were never measured.

---

## HOW OTHER PAPERS REPORT RESULTS

Three dimensions (from Q3 research):
1. **Infrastructure efficiency**: CPU/memory per tenant, DB connections, cost per user
2. **Code quality**: LoC, conditional blocks, implementation effort, cyclomatic complexity
3. **Performance**: Latency (TTFB, TTI, P95/P99), throughput, bundle size

Our paper primarily addresses dimension 2 (code quality) with strong results. Dimension 1 was not measured. Dimension 3 has trade-offs that we acknowledge.

**Standard reporting practices:**
- State mean +/- std dev where possible
- Use tables as primary data presentation
- Compare against clearly stated baselines
- Acknowledge limitations honestly

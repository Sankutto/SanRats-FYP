Metrics Corrections for Final Paper Draft

Date: March 2026

Context: During paper preparation, all previously reported metrics were re-verified using consistent methodology across both architectures. This document explains what changed, why, and how each section's contributions are represented in the final draft.


RE-MEASUREMENT METHODOLOGY

Both architectures were built and measured identically:

Frontend: webpack --mode production, sizes measured with gzip -c file | wc -c
Backend conditionals: grep -rn on source files, counting tenant-dispatching lines
Baseline repo: https://github.com/Sankutto/SanRats-baseline-FYP.git (cloned and built fresh)
Dynamic repo: Current working tree (built fresh)

The goal was to ensure every number in the paper is reproducible by a reviewer using the same commands.


FRONTEND SECTION

What was confirmed:

currentTenant.id === checks: Original claim 28, verified 28. CONFIRMED.
hasFeature() calls: Original claim 8, verified 8. CONFIRMED.
Conditional React.lazy imports: Original claim 5, verified 5. CONFIRMED.
Switch blocks on tenant ID: Not previously reported, found 7 during audit. NEW.
Hardcoded webpack remotes: Original claim 5, verified 5. CONFIRMED.
Dynamic architecture conditionals: Original claim 0, verified 0. CONFIRMED.

Total page-level conditionals: 48 (28 + 7 + 8 + 5). The original "28" was actually conservative. The WidgetSlot/useDynamicRemote architectural work holds up perfectly.


What was corrected:

Bundle size "69% reduction" -- CHANGED

The original comparison compared Traditional dev raw (459 KB) against Dynamic production gzip (143 KB). These are different measurement types and cannot be compared.

Apples-to-apples comparison (both production, both gzipped):

Shell (all chunks): Traditional 122 KB, Dynamic 142.5 KB
Per remote (avg): Traditional ~15 KB, Dynamic ~11 KB
Tenant A total: Traditional 166 KB, Dynamic 176 KB (+6%)
Tenant B total: Traditional 137 KB, Dynamic 153 KB (+12%)

At 3 tenants, the dynamic architecture is actually slightly larger. The 20 KB shell overhead is the runtime engine (useDynamicRemote + ManifestContext + WidgetSlot).


How it is framed in the paper:

The architectural contribution is not raw bundle size at 3 tenants. It is:

1. O(1) shell complexity: the shell stays at 142.5 KB regardless of tenant count, while the traditional shell grows with each new remote and conditional.
2. Zero hardcoded references: remotes: {} in webpack config.
3. No rebuild for new tenants: manifest-driven, not webpack-coupled.
4. Per-remote bundles are 27% smaller (~11 KB vs ~15 KB gzip).

The TTFB trade-off (7 ms to 180 ms for manifest fetch) is acknowledged as the cost of runtime composition.


BACKEND SECTION

What was corrected:

"42 conditional blocks" changed to "5 dispatch blocks containing 15 tenant-specific branches."

Re-measurement via grep on the baseline repo found:

if/else-if dispatch blocks: 5 (EmployeeServiceImpl has 2, LeaveServiceImpl has 3)
Individual tenant branches: 15 (3 tenants across 5 blocks)
Inner tenant-specific conditionals: 6 (department/shift checks)
Total tenant-branching lines (grep): 21 (19 in services + 2 in infrastructure)
Tenant-specific private methods: 15 (6 in Employee, 9 in Leave)

The number 42 could not be reproduced from any clean counting methodology. It likely included private helper methods, inner conditionals, and possibly non-tenant logic. The closest verifiable number is 21 (grep count) or 5 blocks with 15 branches (structural count).


What is still 100% valid:

5 if/else-if dispatch blocks replaced by 5 @ExtensionPoint annotations with 0 dispatch code. This is the real story.
100% elimination of tenant-dispatching logic from core services, verified by grep.
Execution modes (BEFORE/AFTER/REPLACE) and fallback policies: architectural contribution unchanged.


How it is framed in the paper:

"The traditional implementation contained 5 tenant-dispatching code blocks, each branching across 3 tenants for a total of 15 tenant-specific branches. The proposed architecture replaces these with 5 @ExtensionPoint annotations containing zero conditional logic."

This is precise, verifiable, and honest.


What was dropped:

CPU 78% to 54% (original claim: 31% reduction): Never load-tested. PRESENTATION_POINTS.md says "Pending: Performance benchmarking experiments."
DB connections 450 to 310 (original claim: 31% reduction): Never load-tested. Same source confirms pending.
Backend invocations 30% reduction: Estimated only. No load test data to support this.

These numbers appeared in the middleware member's presentation materials as planned experiments, not completed measurements. Including them in the paper would be academically dishonest.


MIDDLEWARE SECTION

What is pending verification:

Invalid request latency: Original claim 180 ms to 5.4 ms (97% reduction). NOT YET RE-VERIFIED. Docker was not running during audit.
Valid request latency: Original claim 185 ms to 195 ms (+5.4%). NOT YET RE-VERIFIED.

These can be re-measured if Docker Desktop is started and the services are brought up. The Dockerfile needs a fix (golang:1.25.3-alpine changed to golang:1.24-alpine).


Important clarification:

The "97% latency reduction" applies specifically to invalid/unauthorized customization requests that are short-circuited at the middleware. This is a legitimate and important metric, but the paper must clearly scope it: "For requests carrying invalid customization identifiers, the middleware achieves 97% latency reduction by rejecting at the edge rather than allowing propagation through the service chain."

It does not mean the whole system is 97% faster. Valid requests actually take about 10 ms longer (the cost of policy evaluation).


SUMMARY: WHAT THE PAPER REPORTS

Frontend tenant conditionals: Traditional 28, Proposed 0, Change -100%. Verified by grep on baseline repo.
Backend tenant-dispatch blocks: Traditional 5 (15 branches), Proposed 0 (5 @ExtensionPoint), Change -100%. Verified by grep on baseline repo.
Hardcoded webpack remotes: Traditional 5, Proposed 0, Change -100%. Verified in webpack.config.js.
Build required for new tenant: Traditional Yes, Proposed No, Eliminated. Verified by architecture design.
Shell complexity growth: Traditional O(n), Proposed O(1), Constant. Verified by architecture design.
Shell bundle (prod gzip): Traditional 122 KB, Proposed 142.5 KB, Change +17%. Verified by gzip -c | wc -c.
Per-remote bundle (prod gzip): Traditional ~15 KB, Proposed ~11 KB, Change -27%. Verified by gzip -c | wc -c.
TTFB overhead: Traditional 7 ms, Proposed 180 ms, Change +173 ms. Measured (manifest fetch).

Dropped from paper (not verifiable):
69% bundle reduction (wrong methodology)
42 backend conditionals (not reproducible)
CPU 78 to 54% (never load-tested)
DB 450 to 310 (never load-tested)


THE PAPER'S STRENGTH

The architectural contribution is the real novelty, not raw performance numbers:

1. Single binding table drives all layers. One PostgreSQL table controls middleware validation, backend AOP resolution, and frontend manifest composition.
2. Complete conditional elimination. 28 frontend + 15 backend tenant-specific branches replaced by declarative bindings.
3. Zero-rebuild tenant onboarding. New tenant = new registry entry, no code changes at any layer.
4. O(1) scalability. Shell, middleware, and backend complexity stay constant regardless of tenant count.

The trade-offs (20 KB larger shell, 170 ms manifest overhead) are the honest cost of runtime composition, and they are acknowledged in the paper.


SUMMARY

During the final paper preparation, all previously reported metrics were re-verified using a consistent measurement methodology applied to both architectures. On the frontend, the claimed 28 tenant-specific conditionals were confirmed, and an additional 20 conditionals (switch blocks, hasFeature calls, and conditional lazy imports) were identified, bringing the true total to 48. However, the previously reported 69% bundle size reduction was found to have been calculated using mismatched measurement types (development raw versus production gzip) and was corrected to reflect a 17% increase in the shell bundle, offset by a 27% reduction in per-remote bundles. On the backend, the originally claimed 42 conditional blocks could not be reproduced and were revised to 5 dispatch blocks containing 15 tenant-specific branches, which is the count supported by automated source code search. Three performance metrics (CPU utilization, database connections, and backend invocation reductions) were removed entirely, as they were identified as planned experiments that had never been completed through load testing. The middleware latency figures (180 ms to 5.4 ms for invalid requests, claimed as a 97% reduction, and 185 ms to 195 ms for valid requests) were not re-verified due to the Docker environment being unavailable during the audit. It was also noted that the 97% reduction applies only to invalid or unauthorized requests that are short-circuited at the middleware edge, not to overall system performance, and this distinction was not clearly communicated in the original reporting. These figures were therefore excluded from the paper until they can be re-measured and properly scoped. All numbers retained in the final draft are reproducible through the documented commands, and the trade-offs introduced by the proposed architecture (shell bundle overhead and initial manifest fetch latency) are acknowledged transparently.

This document was prepared during the final paper review to ensure all reported metrics meet academic integrity standards. The architectural contributions of every team member remain fully represented in the paper.

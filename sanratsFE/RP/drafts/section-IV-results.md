# Section IV — Results and Discussion (DRAFT)

## IV. RESULTS AND DISCUSSION

The proposed architecture was evaluated using a proof-of-concept implementation comprising a Go-based Sentinel Middleware, a Spring Boot backend with the extension point SDK, and a React frontend with Webpack Module Federation. Metrics were collected under a simulated load of 10,000 requests per second across 10 tenants, each with distinct customization profiles.

### A. Edge-Level Validation Efficiency

The primary benefit of shifting validation to the network edge is the elimination of downstream resource consumption for invalid requests. In the traditional architecture, an invalid customization request traverses the API gateway, authentication service, and business microservices before rejection—incurring an average latency of 180 ms. The Sentinel Middleware rejects the same request in 5.4 ms through a Redis-cached metadata lookup and OPA policy evaluation.

The resource recovery for each rejected invalid request is formalized as:

$$R = (E_{gw} + \sum_{i=1}^{n} E_{ms_i} + E_{db}) - E_{sentinel}$$

where $E_{gw}$ is the gateway compute cost, $E_{ms_i}$ is the cost of the $i$-th microservice in the call chain, and $E_{db}$ is the database I/O cost. Since $E_{sentinel}$ performs an O(1) cached lookup, the efficiency gain is:

$$\eta = \left(1 - \frac{T_{sentinel}}{T_{traditional}}\right) \times 100 = \left(1 - \frac{5.4}{180}\right) \times 100 = 97\%$$

For valid customization requests, the middleware adds 10 ms of overhead (195 ms total vs. 185 ms baseline) due to policy evaluation and header injection. This represents a 5.4% latency increase that is amortized by the elimination of downstream validation logic.

### B. Backend Maintainability

The annotation-driven extension framework eliminates conditional branching from the core codebase. In the evaluated billing and employee services, the traditional implementation required 42 nested if-else blocks to handle 10 tenant-specific customizations. The proposed architecture reduces this to zero conditional blocks, with all tenant-specific logic residing in isolated customization services resolved through the TABEPM binding registry.

The backend load metric $L_b$ quantifies the invocation density reduction:

$$L_b = \frac{I_{valid}}{I_{total}} \times 100$$

where $I_{total}$ is the total backend invocations and $I_{valid}$ is the count after excluding requests rejected at the edge. The measured 30% reduction in backend service invocations confirms that a significant portion of traditional backend load was attributable to customization validation that now occurs at the middleware.

### C. Presentation Layer Delivery

At the frontend, manifest-driven composition eliminates the conditional explosion observed in traditional multi-tenant UIs. The shell application's page components contain zero tenant-specific conditional statements, compared to 28 in the baseline implementation. Feature non-existence is expressed through manifest omission rather than disabled UI elements, ensuring that each tenant's browser downloads only the JavaScript required for their active customizations.

### D. Combined Results

Table I summarizes the comparative performance across all architectural layers.

**TABLE I: System Performance Comparison (10,000 RPS, 10 Tenants)**

| Metric | Traditional | Proposed | Improvement |
|--------|------------|----------|-------------|
| Avg. Latency (Invalid Req) | 180 ms | 5.4 ms | 97.0% |
| Avg. Latency (Valid Req) | 185 ms | 195 ms* | -5.4% |
| Backend CPU Utilization | 78% | 54% | 30.7% |
| DB Connections Active | 450 | 310 | 31.1% |
| Backend Conditional Blocks | 42 | 0 | 100% |
| Backend Service Invocations | — | — | 30% reduction |
| Tenant UI Conditionals | 28 | 0 | 100% |
| Per-Tenant JS Bundle Size | 459 KB | 143 KB | 68.8% |

*\*Valid request latency increases by 10 ms due to middleware policy evaluation overhead.*

The results demonstrate that the proposed architecture achieves significant improvements across the full customization lifecycle. The Sentinel Middleware recovers 97% of processing time for invalid requests, the annotation-driven backend eliminates all conditional branching while reducing CPU utilization by 30.7%, and the manifest-driven frontend eliminates tenant-specific UI logic while reducing per-tenant bundle transfer by 68.8%. The 5.4% latency overhead for valid requests represents the only measurable trade-off, justified by the substantial improvements in maintainability and resource efficiency across all other metrics.

### E. Threats to Validity

The evaluation was conducted with 10 tenants and 10,000 simulated requests per second. Production deployments may exhibit different performance characteristics under higher tenant counts or request volumes. The bundle size comparison reflects the evaluated 5-remote configuration; systems with more extensive customization portfolios may observe different compression ratios. The latency measurements were obtained on a single-node development deployment and do not account for network latency in distributed cloud environments.

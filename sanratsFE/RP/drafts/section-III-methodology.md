# Section III — Methodology (DRAFT)

## III. METHODOLOGY

The proposed architecture operationalizes deep customization through a four-stage lifecycle: **Define**, **Validate**, **Execute**, and **Deliver**. Tenant-specific behaviors are first declared as bindings in a centralized metadata registry. Incoming requests carrying customization identifiers are validated at the network edge before reaching the backend. Validated customizations are executed through annotation-driven method interception, and the resulting behavioral variations are delivered to end users through manifest-driven UI composition. A single metadata store—the Tenant-Aware Binding and Extension Point Manager (TABEPM)—serves as the source of truth across all stages, ensuring that no layer maintains independent customization state.

### A. The Extension Binding Registry (TABEPM)

The architecture's central abstraction is a PostgreSQL-backed registry that maps the relationship between tenants, extension points, and customization services. Each binding record associates a tenant identifier with a named extension point key and the endpoint URL of the customization service that implements the tenant-specific behavior. The registry additionally stores the execution mode (BEFORE, AFTER, or REPLACE), a fallback policy, activation status, and optional conditional rules expressed as JSON predicates.

This single table drives three distinct system behaviors: (1) the middleware queries it to determine whether a tenant is authorized for a given customization, (2) the backend resolves it to identify which service to invoke when an annotated method is intercepted, and (3) the presentation layer consumes a derived manifest that maps UI components to page slots based on the binding state. This eliminates the need for feature flags, tenant-specific configuration files, or hardcoded conditional branches at any layer.

### B. Sentinel Middleware: Edge-Level Validation

The Sentinel Middleware is a Go-based gateway that intercepts all incoming API requests and performs early-stage validation before forwarding to backend services. It operates on dedicated infrastructure with its own connection to the TABEPM registry and a Redis cache for frequently accessed binding metadata, ensuring that validation does not compete for resources with business services.

**Policy-as-Code Evaluation.** Authorization decisions are delegated to the Open Policy Agent (OPA) [6], which evaluates Rego policies at runtime. Three policy domains are defined: route-level access control (which API paths a tenant tier may reach), extension entitlement (whether a customization identifier is valid for the requesting tenant), and schema compatibility (whether a customization is supported by the current API version). Policies are version-controlled alongside the codebase and loaded into OPA at startup, enabling declarative governance that is auditable and reproducible.

**Formal Validation Function.** The middleware evaluates a validation function $V$ applied to each incoming request $R = \{T_{id}, C_{id}, E_p, V_s\}$, where $T_{id}$ is the tenant identifier, $C_{id}$ is the customization identifier, $E_p$ is the requested endpoint, and $V_s$ is the system version:

$$V(R) = A(T_{id}, C_{id}) \wedge M(C_{id}, E_p) \wedge K(C_{id}, V_s)$$

where $A$ is the authorization predicate (does the tenant own this customization?), $M$ is the mapping predicate (is the customization applicable to this endpoint?), and $K$ is the compatibility predicate (is the customization supported by the current system version?). If any conjunct evaluates to false, the middleware returns an immediate HTTP error response, preventing the request from consuming any downstream compute resources.

**Short-Circuit Optimization.** The middleware first classifies tenants as "standard" (no active customizations) or "extended" using a cached metadata profile. Standard tenant requests bypass the full validation pipeline entirely, achieving O(1) routing overhead regardless of system-wide customization complexity.

### C. Annotation-Driven Method Execution Hierarchy

To decouple tenant-specific behavior from the core codebase, the backend replaces imperative conditional logic with a declarative extension framework built on Aspect-Oriented Programming (AOP) [7].

**Extension Point Declaration.** Developers annotate methods eligible for tenant-specific behavioral overrides using a custom `@ExtensionPoint` annotation that specifies a unique key, an execution mode, and a fallback policy:

```
@ExtensionPoint(
    key = "employee.validation.rules",
    mode = ExecutionMode.BEFORE,
    fallbackPolicy = FallbackPolicy.USE_DEFAULT
)
```

**Three Execution Modes.** The annotation framework defines three modes that formalize the relationship between default and customized behavior:

- **BEFORE**: The customization service executes first. If it returns a `skipDefault` flag, the default implementation is bypassed entirely; otherwise, the default proceeds after the customization completes.
- **AFTER**: The default implementation executes first. Its result is forwarded to the customization service, which may augment, transform, or replace the output.
- **REPLACE**: The default implementation does not execute. The customization service assumes full responsibility for the method's return value.

This hierarchy allows the single-instance codebase to exhibit multi-instance behavior at the method level without duplicating entire services.

**Fallback Policies.** When a customization invocation fails (timeout, network error, or service unavailability), the system applies one of four declared policies:

- **USE_DEFAULT**: Fall back to the core implementation (safest; no user-visible error).
- **FAIL**: Propagate the failure to the caller (strictest; enforces customization correctness).
- **RETRY**: Attempt one retry, then fall back to the default implementation.
- **SKIP**: Return a null/zero value without executing the default (for non-critical extensions).

**AOP Interception.** At runtime, an aspect-oriented interceptor wraps every annotated method. When a request arrives with a valid customization context (set by the Sentinel Middleware via forwarded headers), the interceptor resolves the corresponding binding from the TABEPM registry, determines the execution mode, and invokes the customization service endpoint via HTTP. If no binding exists for the current tenant and extension point, the interceptor is transparent—the default method executes without modification.

### D. Manifest-Driven Frontend Delivery

The customization lifecycle completes at the presentation layer, where the binding state is projected into a tenant-specific UI manifest. The same TABEPM registry that drives middleware validation and backend execution generates a JSON manifest consumed by the frontend shell application at runtime.

The shell renders generic `WidgetSlot` components that query the manifest by page and slot identifiers. For each slot, the manifest specifies a remote module URL, scope name, and exposed component path. The shell loads the specified component using Webpack Module Federation [10] with dynamically injected script tags—the host application's webpack configuration contains zero hardcoded remote references.

This achieves three properties: (1) adding a new tenant customization requires no frontend code changes or rebuilds, (2) each tenant downloads only the UI components declared in their manifest, eliminating unused code transfer, and (3) the shell application maintains O(1) complexity regardless of tenant count, as component selection is driven by manifest data rather than conditional logic. Feature non-existence is expressed through omission from the manifest rather than through disabled UI elements, ensuring that tenants without a given customization never load its associated code.

---

## REFERENCES USED IN THIS SECTION

- [6] Bálint & Püspök (2018) — OPA evaluation (already in Section II)
- [7] Kiczales et al. (1997) — AOP seminal paper (already in Section II)
- [10] Fintech MFE / Module Federation (already in Section II)

No new references needed for methodology — this section describes OUR system.

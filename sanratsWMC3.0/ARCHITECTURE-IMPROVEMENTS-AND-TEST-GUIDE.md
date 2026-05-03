# WMC 3.0 Architecture Improvements and Test Guide

## Scope
This document summarizes the major architecture/security/reliability improvements implemented in `sanratsWMC3.0`, why each was introduced, and how to test them end-to-end for panel/demo and research evidence.

## Why These Improvements Were Needed
The earlier architecture could execute policy-driven workflows, but it had important production/research gaps:

- Event publication was not durable across DB/broker failures.
- Injection failures were logged but lacked strong resilience controls.
- Policy management lacked full governance lifecycle controls.
- Cross-service traceability was limited for root-cause debugging.
- Benchmarking existed as ad-hoc observation rather than repeatable suite.

The improvements below close those gaps and provide stronger evidence for correctness, resilience, and operational safety.

---

## 1) Durable Event/Outbox Pattern

### What was implemented
- Added persistent outbox event model and repository.
- Changed workflow service-task publishing from direct Rabbit publish to:
  1. write outbox row in DB (transactional with process state)
  2. scheduled outbox publisher sends to RabbitMQ
  3. retries with backoff on failure
  4. marks event `PUBLISHED` or `DEAD` after max attempts
- Applied same outbox flow for RabbitMQ-type injection service calls.

### Files
- `custom-engine-service/src/main/java/com/workflow/customengine/model/OutboxEvent.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/repository/OutboxEventRepository.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/OutboxService.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/OutboxPublisher.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/WorkflowEngine.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/ServiceInvoker.java`

### Why this change
Direct DB update + immediate broker publish can create inconsistency windows:
- DB commit succeeds but broker publish fails.
- Broker publish succeeds but process transaction rolls back.

Outbox guarantees event intent is durable in DB first, then delivered asynchronously/retried.

### Impact
- Stronger reliability for event-driven architecture.
- Reduced risk of lost workflow events.
- Better recovery behavior under transient broker/network failures.

### How to test
1. Start workflow that passes through a service task.
2. Temporarily stop RabbitMQ (or block connectivity).
3. Start process instance.
4. Verify outbox records remain `PENDING` and retries increase.
5. Restore RabbitMQ.
6. Verify outbox records transition to `PUBLISHED` and workflow events get delivered.

---

## 2) Injection Resilience (Circuit Breaker + Retry Profiles)

### What was implemented
- Added in-memory service-level circuit breaker:
  - opens after configurable consecutive failures
  - blocks calls during open interval
  - resets after cooldown and success
- Added retry profiles combining:
  - policy-level `maxRetries`
  - optional per-service metadata:
    - `retry.maxRetries`
    - `retry.initialDelayMs`
    - `retry.multiplier`
    - `retry.maxDelayMs`
- Added configurable injection failure behavior:
  - `CONTINUE`
  - `FAIL_ACTIVITY`

### Files
- `custom-engine-service/src/main/java/com/workflow/customengine/service/ServiceCircuitBreaker.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/ServiceInvoker.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/model/InjectionPolicy.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/InjectionPolicyService.java`
- `custom-engine-service/src/test/java/com/workflow/customengine/service/InjectionPolicyFailureModeTest.java`

### Why this change
External service instability is normal in distributed systems. Without resilience controls, one failing dependency can degrade or collapse workflow throughput.

### Impact
- Better containment of downstream service failures.
- Reduced cascading failures.
- Configurable business behavior on injection failure (`continue` vs `fail-fast`).

### How to test
1. Create policy with failing service endpoint.
2. Set `failureMode=CONTINUE` and run process:
   - injection should fail and be recorded
   - process should continue
3. Set `failureMode=FAIL_ACTIVITY` and run process:
   - process should move to `FAILED`
4. Trigger repeated failures and verify circuit opens (subsequent calls fail fast during open window).

---

## 3) Policy Governance Lifecycle

### What was implemented
- Added lifecycle state to policies:
  - `DRAFT`
  - `PENDING_APPROVAL`
  - `APPROVED`
  - `ACTIVE`
  - `RETIRED`
- Added governance transition service and API endpoints:
  - `POST /api/policies/{id}/submit`
  - `POST /api/policies/{id}/approve`
  - `POST /api/policies/{id}/activate`
  - `POST /api/policies/{id}/retire`
- Added admin-role checks for lifecycle transitions.
- Updated policy execution lookup to execute only `ACTIVE` lifecycle policies.
- Extended audit events for governance transitions.
- Added governance controls in frontend Policy Management.

### Files
- `custom-engine-service/src/main/java/com/workflow/customengine/model/InjectionPolicy.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/PolicyGovernanceService.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/controller/PolicyController.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/InjectionPolicyService.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/model/PolicyAuditLog.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/PolicyAuditService.java`
- `frontend-ui/src/pages/PolicyManagement.jsx`
- `frontend-ui/src/services/policyService.js`

### Why this change
Policy-driven systems are configuration-heavy. Unsafe direct activation can create operational and compliance risk. Lifecycle governance introduces controlled change management.

### Impact
- Safer policy rollout process.
- Stronger auditability for “who approved/activated what”.
- Better research credibility for governance in multi-tenant policy systems.

### How to test
1. Create policy; verify default lifecycle `DRAFT`.
2. Submit policy; verify `PENDING_APPROVAL`.
3. Approve policy; verify `APPROVED` with `approvedBy/approvedAt`.
4. Activate policy; verify lifecycle `ACTIVE` and only active versions are effective.
5. Retire policy; verify lifecycle `RETIRED`, `active=false`, and no further execution.
6. Check `/api/policies/audit-logs` for full transition trail.

---

## 4) Distributed Tracing (Trace ID Propagation)

### What was implemented
- Added request trace filter:
  - accepts/creates `X-Trace-Id`
  - attaches it to request/response and MDC
- Persisted trace context into process variables (`_traceId`).
- Propagated trace ID to:
  - outbox headers
  - injection request payload
  - REST headers for injected service calls
  - injection execution trace context records

### Files
- `custom-engine-service/src/main/java/com/workflow/customengine/trace/TraceContext.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/trace/TraceContextFilter.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/config/SecurityConfig.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/WorkflowEngine.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/InjectionPolicyService.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/OutboxService.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/OutboxPublisher.java`
- `custom-engine-service/src/main/java/com/workflow/customengine/service/ServiceInvoker.java`

### Why this change
Without correlation IDs, diagnosing failures across API, workflow engine, broker, and injected services is slow and error-prone.

### Impact
- Faster cross-service debugging.
- Strong observability story for demo/panel.
- Better forensic traceability for incidents.

### How to test
1. Send API request with custom `X-Trace-Id`.
2. Verify response returns same header.
3. Verify process variable `_traceId` is populated.
4. Verify injection execution trace context includes trace ID.
5. Verify outbox headers include trace ID.
6. Verify downstream service receives `X-Trace-Id` (for REST calls).

---

## 5) Benchmark Suite (Repeatable Performance Evidence)

### What was implemented
- Added benchmark script and scenario guide.
- Script starts process instances repeatedly and captures iteration latency.
- Outputs CSV with raw run data.

### Files
- `scripts/benchmark/run-wmc-benchmark.ps1`
- `scripts/benchmark/README.md`

### Why this change
Research/panel evaluation needs repeatable measurements, not one-off screenshots.

### Impact
- Consistent way to compare baseline vs policy/cache/failure scenarios.
- Better statistical evidence (avg/p95, success ratio).

### How to test
Run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\benchmark\run-wmc-benchmark.ps1 -BaseUrl http://localhost:8081 -TenantId SYSTEM -ProcessKey policyDrivenApproval6.0 -Iterations 20 -BearerToken "<jwt>"
```

Run the same script under each scenario:
- no active policies
- active policies with cold cache
- repeated requests for warm cache
- injection fail with `CONTINUE`
- injection fail with `FAIL_ACTIVITY`

Compare generated CSV summaries.

---

## Additional Policy Improvements Included

### Policy versioning and rollback
- Versioned policy updates and rollback are integrated with governance/audit.
- Rollback creates a new active version based on target version.

### Audit logging
- Extended policy audit actions to cover governance transitions in addition to CRUD/version actions.

### Tenant isolation (already implemented earlier)
- API checks prevent cross-tenant policy/workflow access for non-super-admin users.

---

## Configuration Added

In `custom-engine-service/src/main/resources/application.yml`:

- `wmc.outbox.publish-interval-ms`
- `wmc.outbox.batch-size`
- `wmc.outbox.max-attempts`
- `wmc.outbox.base-backoff-ms`
- `wmc.resilience.circuit.failure-threshold`
- `wmc.resilience.circuit.open-ms`
- tracing sampling set to full (`management.tracing.sampling.probability: 1.0`)

---

## Integrated End-to-End Test Plan

1. **Governance**
- Create policy in `DRAFT`
- Submit -> Approve -> Activate
- Confirm only active policy executes

2. **Failure behavior**
- Configure failing injected service
- Validate `CONTINUE` vs `FAIL_ACTIVITY`

3. **Outbox durability**
- Bring RabbitMQ down
- Start process to generate outbox records
- Bring RabbitMQ up
- Verify eventual publish

4. **Tracing**
- Send requests with explicit `X-Trace-Id`
- Verify propagation across process/injection/outbox

5. **Benchmark**
- Execute benchmark script for all scenarios
- Compare throughput and p95 latency

---

## Research/Presentation Impact Summary

These improvements move WMC from a functional prototype to a stronger architecture candidate with:

- **Reliability:** outbox durability + retry/backoff + circuit breaker
- **Operational safety:** policy lifecycle governance + audited transitions
- **Observability:** end-to-end trace correlation
- **Scientific rigor:** repeatable benchmark workflow with scenario comparisons

This directly supports architecture defense for consistency, fault tolerance, controlled change management, and measurable performance.

---

## Note on local validation in this environment

During implementation in this workspace session, full `mvn test` / frontend build runs were blocked by host memory/pagefile limits.  
Code changes were applied consistently and should be validated on your dev machine/container runtime using the integrated plan above.

# WMC Benchmark Suite

This suite is used to compare baseline and policy-driven workflow behavior in reproducible runs.

## Scenarios

1. `baseline-no-policy`
- No injection policies active.

2. `policy-db-lookup`
- Active policies with cold cache (clear cache/restart).

3. `policy-cache-hit`
- Same request shape repeated to drive cache hits.

4. `policy-injection-failure-continue`
- Failing injected service with `failureMode=CONTINUE`.

5. `policy-injection-failure-fail-activity`
- Failing injected service with `failureMode=FAIL_ACTIVITY`.

## Run

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\benchmark\run-wmc-benchmark.ps1 -BaseUrl http://localhost:8081 -TenantId SYSTEM -ProcessKey policyDrivenApproval6.0 -Iterations 20 -BearerToken "<jwt>"
```

## Metrics to compare

- Throughput:
  - `wmc_process_instances_count_total{status="started"}`
  - `wmc_process_instances_count_total{status="completed"}`
- End-to-end duration:
  - `wmc_process_instance_duration_seconds`
- Policy lookup:
  - `wmc_policy_lookup_total_latency_seconds`
  - `cache_gets_total{cache="injectionPolicyLookup"}`
- Injection reliability:
  - `wmc_injection_execution_count_total`
  - `wmc_injection_execution_latency`

## Expected evidence for panel

- Cache-hit scenario reduces policy lookup p95 versus cold lookup.
- `FAIL_ACTIVITY` raises process failures while `CONTINUE` keeps throughput stable.
- Outbox publisher keeps event delivery eventually consistent (no DB-broker loss window).

# Policy-Driven Service Orchestration Engine

## 🎯 Research Contribution

**Title**: "Policy-Driven Service Orchestration for Multi-Tenant Microservice Platforms"

**Problem**: Traditional BPMN workflow engines require O(N) workflow definitions for N tenants, creating operational overhead and deployment complexity.

**Solution**: Decoupled architecture where:

- **Workflow Skeleton** (BPMN structure) is shared across all tenants
- **Business Logic** (microservices) is dynamically injected per-tenant via policies
- **Runtime Composition** enables tenant-specific behavior without redeploying workflows

**Key Innovation**: Tenant-aware interceptor pattern that transforms static orchestration into dynamic service composition.

---

## 🏗️ Architecture Overview

```
┌──────────────────────────────────────────────────────────────┐
│                     Custom Workflow Engine                   │
│  ┌────────────────────────────────────────────────────────┐  │
│  │         Interceptor Layer (PRE/POST/ERROR)             │  │
│  │  ┌──────────────────────────────────────────────────┐  │  │
│  │  │           Activity Execution                     │  │  │
│  │  │  (SERVICE_TASK, USER_TASK, GATEWAY, etc.)       │  │  │
│  │  └──────────────────────────────────────────────────┘  │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
         ↕                    ↕                    ↕
┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐
│ Policy Service  │  │Service Registry │  │ InjectionExec   │
│                 │  │                 │  │  (Audit Log)    │
│ tenant_policies │  │ service_catalog │  │ execution_trace │
└─────────────────┘  └─────────────────┘  └─────────────────┘
         ↕                    ↕
┌─────────────────────────────────────────────────────────────┐
│              Injected Microservices (Dynamic)               │
│  Fraud Check  │ Risk Scoring │ Compliance │ Custom Services│
└─────────────────────────────────────────────────────────────┘
```

---

## 🔑 Core Concepts

### 1. Injection Policies

Define **WHAT** service to call, **WHEN** to call it, and **FOR WHOM**:

```json
{
  "tenantId": "tenant2",
  "processKey": "eventDrivenApprovalProcess",
  "activityId": "publishValidationRequest",
  "injectionPoint": "BEFORE",
  "serviceKey": "fraud-check",
  "priority": 1,
  "condition": "${amount > 5000}",
  "async": false
}
```

**Injection Points:**

- `BEFORE`: Execute before activity logic
- `AFTER`: Execute after activity logic
- `ON_ERROR`: Execute on activity failure (error handlers)

### 2. Service Registry

Catalog of available microservices:

```json
{
  "serviceKey": "fraud-check",
  "serviceName": "Fraud Detection Service",
  "endpoint": "http://fraud-service:3003/check",
  "protocol": "REST",
  "method": "POST"
}
```

**Supported Protocols:**

- `REST`: HTTP/HTTPS APIs
- `RABBITMQ`: Async messaging
- `GRPC`: High-performance RPC (coming soon)

### 3. Injection Execution Trace

Immutable audit log of every service invocation:

```json
{
  "processInstanceId": "uuid-1234",
  "policyId": "policy-5678",
  "serviceKey": "fraud-check",
  "status": "SUCCESS",
  "requestPayload": "{...}",
  "responsePayload": "{...}",
  "durationMs": 234,
  "traceContext": { "activityId": "publishValidationRequest" }
}
```

---

## 📊 Comparison: Traditional vs Policy-Driven

| Aspect                   | Traditional BPMN             | Policy-Driven Engine              |
| ------------------------ | ---------------------------- | --------------------------------- |
| **Workflow Definitions** | O(N) - one per tenant        | O(1) - shared skeleton            |
| **Tenant Onboarding**    | 2-4 hours (redeploy)         | 5 minutes (add policies)          |
| **Service Language**     | Java only (delegates)        | Any (REST/gRPC)                   |
| **Runtime Changes**      | ❌ Requires redeployment     | ✅ Hot-swappable policies         |
| **Failure Isolation**    | ❌ Engine crashes affect all | ✅ Service crash isolated         |
| **Testing**              | Unit + Integration           | Unit + Integration + Policy tests |
| **Observability**        | Workflow logs only           | + Service traces + Policy audit   |

---

## 🚀 Quick Start

### 1. Build & Run

```bash
# Build custom engine
cd custom-engine-service
mvn clean package

# Run with Docker Compose
cd ../docker
docker-compose up -d --build custom-engine
```

### 2. Register a Service

```bash
curl -X POST http://localhost:8081/api/services \
  -H "Content-Type: application/json" \
  -d '{
    "serviceKey": "my-custom-service",
    "serviceName": "My Custom Logic",
    "endpoint": "http://my-service:8080/process",
    "protocol": "REST",
    "method": "POST"
  }'
```

### 3. Create an Injection Policy

```bash
curl -X POST http://localhost:8081/api/policies \
  -H "Content-Type: application/json" \
  -d '{
    "tenantId": "tenant1",
    "processKey": "eventDrivenApprovalProcess",
    "activityId": "publishValidationRequest",
    "injectionPoint": "BEFORE",
    "serviceKey": "my-custom-service",
    "serviceName": "Custom Validation",
    "priority": 1,
    "async": false
  }'
```

### 4. Start a Workflow

```bash
curl -X POST http://localhost:8081/api/workflow/start \
  -H "Content-Type: application/json" \
  -d '{
    "processKey": "eventDrivenApprovalProcess",
    "tenantId": "tenant1",
    "businessKey": "REQ-001",
    "variables": {
      "amount": 15000,
      "requesterEmail": "alice@tenant1.com",
      "approverEmail": "bob@tenant1.com",
      "department": "Engineering"
    },
    "startedBy": "alice@tenant1.com"
  }'
```

---

## 📖 Example Use Cases

### Use Case 1: Basic Workflow (Tenant1)

**Scenario**: Simple approval process with standard validation

**Injections**: None (uses base workflow only)

**Flow**:

```
Start → Publish Validation → Wait → Check Budget → User Approval → End
```

### Use Case 2: Enhanced Security (Tenant2)

**Scenario**: Financial institution requiring fraud + risk + compliance checks

**Injections**:

1. `fraud-check` BEFORE validation (priority 1)
2. `risk-assessment` BEFORE validation (priority 2)
3. `compliance-check` BEFORE validation (priority 3, condition: amount > 10000)
4. `notification-service` AFTER approval (async)

**Flow**:

```
Start → [Fraud] → [Risk] → [Compliance?] → Validation → ... → [Notify] → End
```

**Result**: Same BPMN, different behavior!

---

## 🛠️ API Reference

### Policies API

```http
GET    /api/policies?tenantId=X&processKey=Y
GET    /api/policies/{id}
POST   /api/policies
PUT    /api/policies/{id}
DELETE /api/policies/{id}
POST   /api/policies/{id}/deactivate
```

### Service Registry API

```http
GET    /api/services?active=true
GET    /api/services/{id}
GET    /api/services/key/{serviceKey}
POST   /api/services
PUT    /api/services/{id}
DELETE /api/services/{id}
```

### Injection Execution API

```http
GET /api/injections?processInstanceId=X
GET /api/injections?tenantId=X&status=FAILED
```

---

## 🔬 Research Claims

### Claim 1: Scalability

**Hypothesis**: O(1) workflows regardless of tenant count

**Evidence**:

- Single BPMN deployed for all tenants
- Policies stored in database (indexed by tenantId)
- Service calls isolated per-tenant

**Validation**: Deploy 100 tenants, measure deployment time (should be constant)

### Claim 2: Latency Trade-off

**Hypothesis**: Policy lookup adds <50ms overhead per activity

**Measurement**:

```
Traditional: Activity execution = T_activity
Policy-Driven: Activity execution = T_activity + T_lookup + T_injection

T_lookup ≈ 5-10ms (DB query with index)
T_injection ≈ varies by service (100-500ms)
```

**Acceptable IF**: Operational savings > latency cost

### Claim 3: Operational Efficiency

**Hypothesis**: Tenant onboarding time reduced from hours to minutes

**Traditional Workflow**:

1. Copy BPMN template (10 min)
2. Modify business logic (30 min)
3. Build & test (60 min)
4. Deploy to production (30 min)
   **Total**: 2+ hours

**Policy-Driven Workflow**:

1. Create policies via API (2 min)
2. Test with sample request (3 min)
   **Total**: 5 minutes

---

## 🧪 Testing Strategy

### Unit Tests

- Policy condition evaluator
- Service invoker (mock HTTP clients)
- Injection execution logic

### Integration Tests

- Full workflow with injected services
- Multi-tenant isolation
- Error handling (service timeouts, failures)

### Policy Tests

- Verify correct service called for each tenant
- Test conditional injections
- Validate priority ordering

---

## 🔍 Observability

### Distributed Tracing

Each injection creates a trace record with:

- Process instance ID
- Activity ID
- Service called
- Request/response payloads
- Duration
- Success/failure status

### Metrics to Track

- Injection count per tenant
- Average injection latency
- Service failure rates
- Policy evaluation time

---

## 🚧 Limitations & Future Work

### Current Limitations

1. **Synchronous Only**: Async injections don't block (fire-and-forget)
2. **Simple Conditions**: Basic ${var > value} expressions
3. **No Compensation**: Injections can't be rolled back
4. **REST Bias**: gRPC support not implemented

### Roadmap

- [ ] OpenTelemetry integration
- [ ] GraphQL service support
- [ ] Policy versioning & rollback
- [ ] Circuit breakers per service
- [ ] Caching for policy lookups
- [ ] Visual policy builder UI

---

## 📚 Research Paper Outline

**Title**: "Policy-Driven Service Orchestration for Multi-Tenant Microservice Platforms"

**Sections**:

1. **Introduction**: BPMN rigidity problem in multi-tenant systems
2. **Related Work**: Service meshes, workflow engines, policy engines
3. **Architecture**: Interceptor pattern, policy model, service registry
4. **Implementation**: Custom engine + injection framework
5. **Evaluation**: Performance, scalability, operational efficiency
6. **Discussion**: Trade-offs, limitations, future directions
7. **Conclusion**: Dynamic composition > static orchestration

---

## 🤝 Contributing

This is a research prototype. Contributions welcome:

- Implement gRPC support
- Add circuit breakers
- Create policy builder UI
- Write academic paper analysis

---

## 📄 License

MIT License - Use for research, education, or production

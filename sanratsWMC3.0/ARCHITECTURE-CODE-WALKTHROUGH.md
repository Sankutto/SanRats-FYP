# 🏗️ Policy-Driven Architecture - Code Walkthrough

## Overview
This system dynamically injects microservices into BPMN workflow execution using a **policy-based interceptor pattern**.

---

## 📊 Data Models

### 1. **InjectionPolicy** - WHAT to inject, WHEN, and FOR WHOM
```java
@Entity
@Table(name = "injection_policies")
public class InjectionPolicy {
    String id;                      // UUID
    String tenantId;                // "tenant1", "tenant2", etc.
    String processKey;              // "eventDrivenApprovalProcess"
    String activityId;              // "publishValidationRequest"
    InjectionPoint injectionPoint;  // BEFORE | AFTER | ON_ERROR
    String serviceKey;              // "fraud-check"
    String serviceName;             // "Fraud Detection Service"
    Integer priority;               // 1, 2, 3... (execution order)
    Boolean async;                  // sync or async call
    Boolean active;                 // enabled?
    String condition;               // "${amount > 10000}" (optional)
    Long timeoutMs;                 // 5000ms
    Integer maxRetries;             // 3
}
```

**Example Policy Record:**
```json
{
  "tenantId": "tenant2",
  "processKey": "eventDrivenApprovalProcess",
  "activityId": "publishValidationRequest",
  "injectionPoint": "BEFORE",
  "serviceKey": "fraud-check",
  "priority": 1,
  "condition": "${amount > 5000}"
}
```

---

### 2. **ServiceRegistry** - WHERE are the services (Endpoints)
```java
@Entity
@Table(name = "service_registry")
public class ServiceRegistry {
    String id;                  // UUID
    String serviceKey;          // "fraud-check" (unique)
    String serviceName;         // "Fraud Detection Service"
    String endpoint;            // "http://fraud-service:3003/check"
    Protocol protocol;          // REST | RABBITMQ | GRPC
    String method;              // "POST" | "GET"
    Map<String,String> metadata;
    Boolean active;             // is service available?
    Boolean healthy;            // last health check
}
```

**Example Service Record:**
```json
{
  "serviceKey": "fraud-check",
  "serviceName": "Fraud Detection Service",
  "endpoint": "http://fraud-check-service:3003/check",
  "protocol": "REST",
  "method": "POST"
}
```

---

### 3. **InjectionExecution** - Audit Log (WHAT happened)
```java
@Entity
@Table(name = "injection_executions")
public class InjectionExecution {
    String id;
    String processInstanceId;       // Which workflow run
    String policyId;                // Which policy triggered
    String serviceKey;              // Which service called
    String tenantId;                
    ExecutionStatus status;         // SUCCESS | FAILED | TIMEOUT
    String requestPayload;          // JSON sent to service
    String responsePayload;         // JSON received
    String errorMessage;            
    Long durationMs;                // Performance metric
    Integer retryCount;             
    Map<String,String> traceContext;
}
```

---

## 🔄 Execution Flow

### **Step 1: Process Starts**
```java
// WorkflowEngine.java - Line 28
public ProcessInstance startProcess(String processKey, String tenantId, 
                                   String businessKey, Map<String, Object> variables) {
    
    // 1. Find BPMN definition (can be tenant-specific or wildcard "*")
    ProcessDefinition processDef = processDefRepository
        .findByProcessKeyAndTenantIdAndActiveTrue(processKey, tenantId)
        .or(() -> processDefRepository.findByProcessKeyAndTenantId(processKey, "*"))
        .orElseThrow();
    
    // 2. Create process instance with variables
    ProcessInstance instance = new ProcessInstance();
    instance.setProcessKey(processKey);
    instance.setTenantId(tenantId);
    instance.setVariables(variables);
    instance.setState(RUNNING);
    
    // 3. Execute first activity
    executeActivity(instance);
}
```

---

### **Step 2: Activity Execution with Injection Points**
```java
// WorkflowEngine.java - Line 80
public void executeActivity(ProcessInstance instance) {
    ActivityDefinition activity = activityDefRepository
        .findByActivityId(instance.getCurrentActivityId())
        .orElseThrow();
    
    log.info("🔄 Executing activity: {}", activity.getActivityName());
    
    // ⭐ INJECTION POINT 1: BEFORE activity
    injectionPolicyService.executeInjections(
        instance, 
        activity.getActivityId(), 
        InjectionPoint.BEFORE
    );
    
    try {
        // Execute the actual activity (SERVICE_TASK, USER_TASK, GATEWAY, etc.)
        switch (activity.getActivityType()) {
            case SERVICE_TASK -> executeServiceTask(instance, activity);
            case USER_TASK -> executeUserTask(instance, activity);
            case EXCLUSIVE_GATEWAY -> executeGateway(instance, activity);
        }
        
        // ⭐ INJECTION POINT 2: AFTER activity
        injectionPolicyService.executeInjections(
            instance, 
            activity.getActivityId(), 
            InjectionPoint.AFTER
        );
        
    } catch (Exception e) {
        // ⭐ INJECTION POINT 3: ON_ERROR
        injectionPolicyService.executeInjections(
            instance, 
            activity.getActivityId(), 
            InjectionPoint.ON_ERROR
        );
        throw e;
    }
}
```

---

### **Step 3: Policy Lookup and Filtering**
```java
// InjectionPolicyService.java - Line 47
public void executeInjections(ProcessInstance instance, String activityId, 
                              InjectionPoint point) {
    
    // 1. Query policies from database
    List<InjectionPolicy> policies = policyRepository
        .findByTenantIdAndProcessKeyAndActivityIdAndInjectionPointAndActiveTrue(
            instance.getTenantId(),      // "tenant2"
            instance.getProcessKey(),    // "eventDrivenApprovalProcess"
            activityId,                  // "publishValidationRequest"
            point                        // BEFORE
        );
    
    // 2. Sort by priority
    policies = policies.stream()
        .sorted(Comparator.comparingInt(InjectionPolicy::getPriority))
        .toList();
    
    if (policies.isEmpty()) {
        log.debug("No injection policies - skip");
        return;
    }
    
    log.info("🔧 Found {} injections for {}", policies.size(), activityId);
    
    // 3. Execute each policy
    for (InjectionPolicy policy : policies) {
        
        // Check condition (e.g., "${amount > 10000}")
        if (policy.getCondition() != null) {
            boolean conditionMet = evaluateCondition(
                policy.getCondition(), 
                instance.getVariables()
            );
            if (!conditionMet) {
                log.debug("Skipping {} - condition not met", policy.getServiceKey());
                continue;
            }
        }
        
        // Execute the injection
        executeInjection(instance, policy);
    }
}
```

---

### **Step 4: Service Invocation**
```java
// InjectionPolicyService.java - Line 78
public void executeInjection(ProcessInstance instance, InjectionPolicy policy) {
    
    // 1. Create audit log entry
    InjectionExecution execution = new InjectionExecution();
    execution.setProcessInstanceId(instance.getId());
    execution.setPolicyId(policy.getId());
    execution.setServiceKey(policy.getServiceKey());
    execution.setStatus(IN_PROGRESS);
    executionRepository.save(execution);
    
    // 2. Lookup service endpoint from registry
    ServiceRegistry service = serviceRegistryRepository
        .findByServiceKeyAndActiveTrue(policy.getServiceKey())
        .orElseThrow(() -> 
            new RuntimeException("Service not found: " + policy.getServiceKey()));
    
    // 3. Build request payload (merge process variables)
    Map<String, Object> request = new HashMap<>();
    request.put("processInstanceId", instance.getId());
    request.put("tenantId", instance.getTenantId());
    request.putAll(instance.getVariables());  // amount, requesterEmail, etc.
    
    execution.setRequestPayload(toJson(request));
    
    // 4. Invoke the external service
    long startTime = System.currentTimeMillis();
    
    Map<String, Object> response = serviceInvoker.invoke(
        service,                    // fraud-check service
        request,                    // {amount: 15000, ...}
        policy.getTimeoutMs(),      // 5000ms
        policy.getMaxRetries()      // 3
    );
    
    long duration = System.currentTimeMillis() - startTime;
    
    // 5. Record result
    execution.setStatus(SUCCESS);
    execution.setResponsePayload(toJson(response));
    execution.setDurationMs(duration);
    executionRepository.save(execution);
    
    // 6. Merge response variables back into process
    if (response.containsKey("variables")) {
        Map<String, Object> newVars = response.get("variables");
        instance.getVariables().putAll(newVars);  // fraudScore: 85
    }
}
```

---

### **Step 5: HTTP Service Call**
```java
// ServiceInvoker.java - Line 28
public Map<String, Object> invoke(ServiceRegistry service, 
                                 Map<String, Object> request) {
    
    log.info("🚀 Invoking service: {} ({})", 
        service.getServiceKey(), 
        service.getProtocol()
    );
    
    switch (service.getProtocol()) {
        case REST -> {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<Map<String, Object>> entity = 
                new HttpEntity<>(request, headers);
            
            // HTTP POST to http://fraud-service:3003/check
            ResponseEntity<Map> response = restTemplate.postForEntity(
                service.getEndpoint(),  // "http://fraud-service:3003/check"
                entity,
                Map.class
            );
            
            if (response.getStatusCode().is2xxSuccessful()) {
                return response.getBody();  // {fraudScore: 85, approved: false}
            } else {
                throw new RuntimeException("Service error: " + response.getStatusCode());
            }
        }
        
        case RABBITMQ -> {
            // Publish to message queue (async)
            rabbitTemplate.convertAndSend(
                "workflow.events",
                service.getServiceKey(),
                request
            );
            return Map.of("status", "PUBLISHED");
        }
    }
}
```

---

## 🎬 Complete Example Execution

### **Scenario**: Tenant2 starts approval process with amount=$15,000

```
User Action:
  POST /api/workflow/start
  {
    "processKey": "eventDrivenApprovalProcess",
    "tenantId": "tenant2",
    "variables": {"amount": 15000, "requesterEmail": "alice@tenant2.com"}
  }

┌─────────────────────────────────────────────────────────────────┐
│ 1. WorkflowEngine.startProcess()                                │
│    - Create ProcessInstance(id=UUID-1234, tenant=tenant2)       │
│    - Find first activity: "publishValidationRequest"            │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 2. WorkflowEngine.executeActivity("publishValidationRequest")  │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 3. InjectionPolicyService.executeInjections(BEFORE)            │
│    SQL Query:                                                    │
│    SELECT * FROM injection_policies                             │
│    WHERE tenantId='tenant2'                                     │
│      AND processKey='eventDrivenApprovalProcess'                │
│      AND activityId='publishValidationRequest'                  │
│      AND injectionPoint='BEFORE'                                │
│      AND active=true                                            │
│    ORDER BY priority ASC                                        │
│                                                                  │
│    Results:                                                      │
│    - Priority 1: fraud-check (no condition)                     │
│    - Priority 2: risk-assessment (no condition)                 │
│    - Priority 3: compliance-check (condition: ${amount>10000})  │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 4. Execute Policy #1: fraud-check                              │
│    - Lookup ServiceRegistry(serviceKey='fraud-check')           │
│    - Found: http://fraud-check-service:3003/check              │
│    - POST request with payload:                                 │
│      {                                                          │
│        "processInstanceId": "UUID-1234",                        │
│        "tenantId": "tenant2",                                   │
│        "amount": 15000,                                         │
│        "requesterEmail": "alice@tenant2.com"                    │
│      }                                                          │
│    - Response (234ms):                                          │
│      {                                                          │
│        "fraudScore": 85,                                        │
│        "approved": false,                                       │
│        "reason": "High amount flagged"                          │
│      }                                                          │
│    - Log to injection_executions:                               │
│      {status: SUCCESS, durationMs: 234, responsePayload: ...}  │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 5. Execute Policy #2: risk-assessment                          │
│    - POST http://risk-assessment-service:3004/assess           │
│    - Response (456ms): {riskLevel: "MEDIUM", score: 62}        │
│    - Log to injection_executions                                │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 6. Execute Policy #3: compliance-check                         │
│    - Evaluate condition: ${amount > 10000} = true ✅            │
│    - POST http://compliance-check-service:3005/validate        │
│    - Response (189ms): {compliant: true, regulation: "KYC"}    │
│    - Log to injection_executions                                │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 7. Execute Activity Logic (publishValidationRequest)           │
│    - Publish to RabbitMQ: workflow.events/validation.request   │
│    - Move to next activity                                      │
└─────────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────────┐
│ 8. InjectionPolicyService.executeInjections(AFTER)             │
│    - Query AFTER policies... (none found for this activity)    │
└─────────────────────────────────────────────────────────────────┘

Total Time: 879ms (234 + 456 + 189 for injections)
```

---

## 🎯 Key Advantages

### **1. O(1) Workflow Definitions**
```
Traditional BPMN:
  tenant1.bpmn (approval only)
  tenant2.bpmn (approval + fraud + risk + compliance)
  tenant3.bpmn (approval + custom validation)
  ... 100 tenants = 100 BPMN files

Policy-Driven:
  approval.bpmn (ONE file, shared by all tenants)
  + 300 policy records in database
```

### **2. Hot-Swappable Logic**
```sql
-- Enable fraud check for tenant1 (no redeployment needed!)
INSERT INTO injection_policies (tenant_id, process_key, activity_id, injection_point, service_key)
VALUES ('tenant1', 'eventDrivenApprovalProcess', 'publishValidationRequest', 'BEFORE', 'fraud-check');

-- Disable immediately
UPDATE injection_policies SET active=false WHERE id='UUID-5678';
```

### **3. Polyglot Services**
```
Workflow Engine: Java/Spring Boot
fraud-check: Node.js/Express
risk-assessment: Python/Flask
compliance-check: Go/Gin
notification-service: Node.js/RabbitMQ

All communicate via REST/RabbitMQ - no tight coupling!
```

### **4. Full Observability**
```sql
-- What services were called for this workflow run?
SELECT service_key, status, duration_ms, response_payload
FROM injection_executions
WHERE process_instance_id = 'UUID-1234'
ORDER BY start_time;

-- Which policies are failing most often?
SELECT policy_id, service_key, COUNT(*) as failures
FROM injection_executions
WHERE status = 'FAILED'
GROUP BY policy_id, service_key
ORDER BY failures DESC;
```

---

## 📚 File Map

```
custom-engine-service/
├── model/
│   ├── InjectionPolicy.java         # Policy definition entity
│   ├── ServiceRegistry.java         # Service catalog entity
│   ├── InjectionExecution.java      # Audit log entity
│   ├── ProcessInstance.java         # Workflow instance
│   └── ActivityDefinition.java      # BPMN activities
├── service/
│   ├── WorkflowEngine.java          # ⭐ Main orchestrator (3 injection points)
│   ├── InjectionPolicyService.java  # ⭐ Policy lookup & execution
│   └── ServiceInvoker.java          # ⭐ HTTP/RabbitMQ caller
├── controller/
│   ├── WorkflowController.java      # Workflow APIs
│   ├── PolicyController.java        # Policy CRUD APIs
│   └── ServiceRegistryController.java # Service CRUD APIs
└── repository/
    ├── InjectionPolicyRepository.java
    ├── ServiceRegistryRepository.java
    └── InjectionExecutionRepository.java

frontend-ui/
├── pages/
│   ├── PolicyManagement.jsx         # Admin UI for policies
│   └── ServiceRegistry.jsx          # Admin UI for services
└── services/
    └── policyService.js              # API client
```

---

## 🧪 Testing the Architecture

### 1. **Register a Service**
```bash
POST http://localhost:8081/api/services
{
  "serviceKey": "custom-validator",
  "serviceName": "Custom Business Rules",
  "endpoint": "http://my-service:8080/validate",
  "protocol": "REST",
  "method": "POST"
}
```

### 2. **Create a Policy**
```bash
POST http://localhost:8081/api/policies
{
  "tenantId": "tenant3",
  "processKey": "eventDrivenApprovalProcess",
  "activityId": "publishValidationRequest",
  "injectionPoint": "BEFORE",
  "serviceKey": "custom-validator",
  "priority": 1,
  "condition": "${department == 'Finance'}"
}
```

### 3. **Start a Workflow**
```bash
POST http://localhost:8081/api/workflow/start
{
  "processKey": "eventDrivenApprovalProcess",
  "tenantId": "tenant3",
  "variables": {
    "amount": 25000,
    "department": "Finance",
    "requester": "john@tenant3.com"
  }
}
```

### 4. **Check Audit Logs**
```bash
GET http://localhost:8081/api/injections?processInstanceId=UUID-1234
```

---

**This architecture enables true multi-tenancy with O(1) workflows and dynamic service composition! 🚀**

# Policy-Driven Workflow Engine - Sequence Diagram

## Complete System Flow

```mermaid
sequenceDiagram
    actor User
    participant UI as Frontend UI<br/>(React + Vite)
    participant Auth as JWT Auth Filter
    participant Controller as Workflow Controller<br/>(Spring Boot)
    participant Parser as BPMN Parser
    participant Engine as Workflow Engine
    participant PolicySvc as Injection Policy Service
    participant DB as PostgreSQL Database
    participant RabbitMQ as RabbitMQ Broker
    participant Workers as SaaS Workers<br/>(External Services)

    Note over User,Workers: Phase 1: BPMN Deployment

    User->>UI: Upload BPMN XML File
    UI->>Controller: POST /api/workflow/deploy
    Controller->>Parser: parseBpmn(xmlContent, tenantId)
    Parser->>Parser: Parse XML, Extract Activities
    Parser->>DB: Save ProcessDefinition
    Parser->>DB: Save ActivityDefinitions
    DB-->>Parser: Deployment ID
    Parser-->>Controller: ProcessDefinition
    Controller-->>UI: DeploymentResponse
    UI-->>User: ✅ BPMN Deployed Successfully

    Note over User,Workers: Phase 2: Policy Configuration

    User->>UI: Configure Injection Policies<br/>(Service Mapping)
    Note over User: Specify: Activity + Timing (BEFORE/AFTER)<br/>+ Service Name + Tenant
    UI->>Controller: POST /api/policies
    Controller->>DB: Save InjectionPolicy<br/>(tenantId, processKey, activityId,<br/>timing, serviceName)
    DB-->>Controller: Policy Saved
    Controller-->>UI: Policy Created
    UI-->>User: ✅ Policy Configured

    Note over User,Workers: Phase 3: Process Execution

    User->>UI: Start Process Instance
    UI->>Auth: JWT Token
    Auth->>Auth: Validate & Extract TenantID
    Auth->>Controller: Request + TenantContext
    Controller->>Engine: startProcess(processKey, tenantId, variables)
    Engine->>DB: Create ProcessInstance (RUNNING)
    Engine->>DB: Get ActivityDefinitions for Process

    loop For Each Activity in Sequence

        alt Activity Type: START_EVENT
            Engine->>Engine: Execute Start Event
            Note over Engine: Initialize process variables

        else Activity Type: SERVICE_TASK

            rect rgb(220, 240, 255)
                Note over Engine,Workers: Policy-Driven Service Injection

                Engine->>PolicySvc: Check Policies BEFORE Activity
                PolicySvc->>DB: Find InjectionPolicies<br/>(tenantId, processKey, activityId, BEFORE)
                DB-->>PolicySvc: Matching Policies

                alt Policies Found
                    PolicySvc->>RabbitMQ: Publish Message<br/>{policyId, instanceId, tenantId,<br/>serviceName, variables}
                    PolicySvc->>DB: Save InjectionExecution (PENDING)
                    RabbitMQ-->>Workers: Consume Message
                    Workers->>Workers: Execute Service Logic<br/>(validation, fraud-check, etc.)
                    Workers-->>RabbitMQ: Publish Result<br/>{executionId, status, result}
                    RabbitMQ-->>PolicySvc: Consume Result
                    PolicySvc->>DB: Update InjectionExecution<br/>(COMPLETED/FAILED, result)
                    PolicySvc-->>Engine: Service Completed
                else No Policies
                    Note over Engine,PolicySvc: Skip injection, continue
                end

                Engine->>Engine: Execute Service Task Logic

                Engine->>PolicySvc: Check Policies AFTER Activity
                PolicySvc->>DB: Find InjectionPolicies<br/>(tenantId, processKey, activityId, AFTER)

                alt Policies Found
                    PolicySvc->>RabbitMQ: Publish Message (same flow)
                    Note over RabbitMQ,Workers: Similar AFTER injection flow
                end
            end

            Engine->>DB: Update ProcessInstance<br/>(currentActivityId = next)

        else Activity Type: USER_TASK

            Engine->>PolicySvc: Check Policies BEFORE
            Note over Engine,Workers: Policy injection (same as service task)

            Engine->>DB: Create UserTask<br/>(assignee, state=CREATED)
            Engine->>DB: Update ProcessInstance<br/>(state=WAITING, currentActivityId)
            Engine-->>Controller: Process Waiting

            Note over User,Engine: ⏸️ Process Paused - Waiting for User Input

            User->>UI: View My Tasks
            UI->>Controller: GET /api/tenants/{id}/tasks
            Controller->>DB: Find UserTasks<br/>(tenantId, state=CREATED)
            DB-->>Controller: Active Tasks
            Controller-->>UI: Task List
            UI-->>User: Display Tasks with<br/>Approve/Reject Buttons

            User->>UI: Complete Task<br/>(Approve/Reject + Comments)
            UI->>Controller: POST /api/tenants/{id}/tasks/{taskId}/complete<br/>{approved: true, comments: "..."}
            Controller->>Engine: completeUserTask(taskId, variables)
            Engine->>DB: Update UserTask<br/>(state=COMPLETED, completedAt, completedBy)
            Engine->>DB: Merge variables into ProcessInstance

            Engine->>PolicySvc: Check Policies AFTER
            Note over Engine,Workers: Policy injection (same as service task)

            Engine->>Engine: Continue to Next Activity

        else Activity Type: EXCLUSIVE_GATEWAY

            Engine->>Engine: Evaluate Condition<br/>${approved == true}
            Engine->>DB: Get ProcessInstance Variables

            alt Condition True
                Engine->>Engine: Follow True Path<br/>(nextActivityId)
            else Condition False
                Engine->>Engine: Follow False Path<br/>(alternativeActivityId)
            end

            Engine->>DB: Update currentActivityId

        else Activity Type: END_EVENT

            Engine->>DB: Update ProcessInstance<br/>(state=COMPLETED, endTime)
            Engine-->>Controller: Process Completed
        end
    end

    Controller-->>UI: Process Instance Response
    UI-->>User: ✅ Process Completed

    Note over User,Workers: Phase 4: Monitoring & Analytics

    User->>UI: View Process Monitor
    UI->>Controller: GET /api/tenants/{id}/instances/{instanceId}
    Controller->>DB: Get ProcessInstance + Activities
    Controller->>DB: Get InjectionExecutions<br/>(count per activity)
    Controller->>DB: Get UserTasks (status)

    Controller->>Controller: Build Activity Timeline<br/>with Status (COMPLETED/ACTIVE/PENDING)<br/>and Injection Count

    Controller-->>UI: ProcessInstanceDetailsResponse<br/>{activities: [{activityName, status,<br/>injectionCount, ...}]}

    UI->>UI: Render Timeline with<br/>Status Badges + Injection Chips
    UI-->>User: Visual Process Flow<br/>showing tenant-specific differences

```

## Key Components

### 1. Frontend UI (React + Vite)

- **Process Monitor**: Timeline visualization with activity status
- **Task List**: User task management with Approve/Reject buttons
- **Policy Management**: Configure service injections per tenant
- **BPMN Deployment**: Upload and deploy workflow definitions

### 2. Custom Engine Service (Spring Boot)

- **BpmnParser**: Parses BPMN XML into ProcessDefinition + ActivityDefinitions
- **WorkflowEngine**: Sequential activity execution with state management
- **InjectionPolicyService**: Policy-driven service orchestration via RabbitMQ
- **WorkflowController**: REST API endpoints for all operations

### 3. Data Layer (PostgreSQL)

- **process_definitions**: BPMN metadata
- **activity_definitions**: Individual activities (tasks, gateways, events)
- **process_instances**: Runtime process state
- **user_tasks**: Human tasks waiting for completion
- **injection_policies**: Tenant-specific service mappings
- **injection_executions**: Audit trail of service invocations

### 4. Message Broker (RabbitMQ)

- **Policy-based routing**: Different tenants invoke different services
- **Asynchronous execution**: Non-blocking service calls
- **Result tracking**: Execution status and output captured

### 5. SaaS Workers (Node.js)

- **Tenant-isolated services**: validation-service, fraud-check, risk-assessment, notification-service
- **RabbitMQ consumers**: Listen for policy-driven invocations
- **Business logic execution**: External system integration

## Activity Status Logic

```mermaid
graph TD
    A[Activity Reached] --> B{Is Current Activity?}
    B -->|Yes| C[Status: ACTIVE]
    B -->|No| D{Activity Type?}
    D -->|START_EVENT| E[Status: COMPLETED]
    D -->|Other| F{Has Injection Executions?}
    F -->|Yes, Count > 0| E
    F -->|No| G{Has User Task?}
    G -->|Yes, Completed| E
    G -->|Yes, Active| C
    G -->|No| H{Process Ended?}
    H -->|Yes, Not Executed| I[Status: SKIPPED]
    H -->|No| J[Status: PENDING]
```

## Tenant Isolation

Each tenant sees different behavior from the SAME BPMN:

- **Tenant1**: Pre-Validation → validation-service (1 injection)
- **Tenant2**: Pre-Validation → fraud-check + risk-assessment (2 injections)

Same XML, different policies = different execution paths! 🎯

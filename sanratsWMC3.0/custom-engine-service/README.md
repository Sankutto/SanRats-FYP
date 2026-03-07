# Custom Workflow Engine

A lightweight, event-driven workflow engine built from scratch using Spring Boot, PostgreSQL, and RabbitMQ.

## Features

- ✅ Event-driven architecture (RabbitMQ integration)
- ✅ Service tasks (publish messages)
- ✅ Receive tasks (wait for external events)
- ✅ User tasks (human approvals)
- ✅ Exclusive gateways (decision points)
- ✅ Variable management
- ✅ Multi-tenancy support
- ✅ REST API

## Architecture

```
ProcessDefinition (BPMN-like structure)
    ↓
ActivityDefinition (Tasks, Gateways, Events)
    ↓
ProcessInstance (Running workflow)
    ↓
UserTask (Human tasks)
```

## Running

```bash
# Build
mvn clean package

# Run (requires PostgreSQL and RabbitMQ)
java -jar target/custom-engine-service-1.0.0.jar
```

## API Endpoints

### Start Process

```bash
POST http://localhost:8081/api/workflow/start
{
  "processKey": "eventDrivenApprovalProcess",
  "tenantId": "system",
  "businessKey": "REQ-001",
  "variables": {
    "requesterEmail": "user@example.com",
    "approverEmail": "manager@example.com",
    "amount": 5000,
    "department": "IT",
    "requestType": "purchase"
  },
  "startedBy": "admin"
}
```

### Get Process Instances

```bash
GET http://localhost:8081/api/workflow/instances?tenantId=system
```

### Get User Tasks

```bash
GET http://localhost:8081/api/workflow/tasks?tenantId=system&assignee=manager@example.com
```

### Complete Task

```bash
POST http://localhost:8081/api/workflow/tasks/{taskId}/complete?completedBy=manager
{
  "approved": true,
  "comments": "Looks good"
}
```

## How It Works

1. **Process Definition** - Workflow structure stored in database
2. **Start Process** - Creates ProcessInstance
3. **Workflow Engine** - Executes activities sequentially
4. **Service Task** - Publishes message to RabbitMQ
5. **Receive Task** - Waits (sets state=WAITING)
6. **External Service** - Processes message, sends response
7. **Consumer** - Receives response, calls `continueProcess()`
8. **User Task** - Creates task, waits for completion
9. **Complete Task** - Calls `continueProcess()` with variables
10. **Gateway** - Evaluates condition, chooses path
11. **End Event** - Sets state=COMPLETED

## Differences from Flowable

| Feature         | Flowable        | Custom Engine            |
| --------------- | --------------- | ------------------------ |
| BPMN XML        | ✅ Full support | ❌ Programmatic only     |
| Timers          | ✅ Built-in     | ❌ Not implemented       |
| Subprocesses    | ✅ Supported    | ❌ Not implemented       |
| Signals         | ✅ Supported    | ⚠️ Via RabbitMQ messages |
| Job Executor    | ✅ Async jobs   | ❌ Synchronous           |
| History         | ✅ Full audit   | ❌ Basic only            |
| Camunda Modeler | ✅ Compatible   | ❌ Need custom UI        |

## Advantages

- 🎯 Simple, understandable code
- 🚀 No complex dependencies
- 📦 Lightweight (< 1MB vs Flowable 50MB+)
- 🔧 Full control over execution
- 📚 Learning tool for workflow concepts

## Limitations

- No BPMN XML parsing (deploy via Java code)
- No timer events
- Simple expression language
- No compensation/error handling
- No parallel gateways
- No async job executor

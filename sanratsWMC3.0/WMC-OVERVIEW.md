# WMC Overview (Simple → Detailed)

## 1) What Is Workflow Management? (Very Simple)

Workflow management means **organizing work as steps** that happen in order.  
Instead of people deciding each step manually, a workflow system:

- starts a process
- moves step by step
- waits for approvals or results
- finishes when all steps are done

Example:  
**Purchase Request** → Validate budget → Approve → Notify → Done

## 2) What Is BPMN? (Very Simple)

**BPMN (Business Process Model and Notation)** is a standard way to **draw workflows**.  
It uses symbols like:

- **Start/End events** (where a process begins/finishes)
- **Tasks** (work steps)
- **Gateways** (decision points)
- **Flows** (arrows between steps)

Why BPMN is useful:

- It is easy to read by humans.
- It is also executable by workflow engines.

## 3) Why We Need It

In real systems, the same process happens many times and for many tenants.  
If every tenant needs a different version of the workflow, it becomes hard to maintain.

This is the core problem discussed in the IEEE draft:

- **Model-per-tenant** = too many BPMN files
- **Hard to maintain** as tenants grow
- **Slow onboarding**

## 4) What Is WMC?

**WMC (Workflow Management Core)** is the engine and services in this project that:

- run workflows
- handle multi-tenancy
- inject tenant-specific logic **at runtime**

Instead of copying BPMN for every tenant, WMC keeps **one shared workflow**  
and uses **policies** to inject tenant-specific services.

## 5) Simple Architecture (High Level)

```
UI → WMC Engine → RabbitMQ → Services
               ↑         ↓
             Policies   Results
```

Key idea:

- BPMN is shared
- Policies decide which microservices run for each tenant

## 6) How WMC Works (Small Detail)

1. **Start Process**  
   A user starts a workflow with variables.

2. **Run Activity**  
   Engine executes the next BPMN step.

3. **Injection Points**  
   Before/After a step, WMC checks policies:
   - If policy matches tenant + activity, it calls service

4. **Service Response**  
   Service returns variables → WMC merges them → continues flow

5. **Finish**  
   Process ends when BPMN reaches end event.

## 7) Core WMC Components (Concrete)

- **Custom Workflow Engine**: executes BPMN activities
- **Policy Engine**: selects injections per tenant
- **Service Registry**: stores endpoints and protocols
- **RabbitMQ**: event-driven communication
- **Execution Trace**: audit of each injection

## 8) Connection to IEEE Draft

The IEEE draft explains:

- **Shared workflow skeleton**
- **Runtime service injection**
- **Tenant-based policy matching**
- **Performance and scalability evaluation**

WMC is the **implementation** of those ideas.  
It allows research measurements such as:

- policy lookup time
- injection latency
- onboarding cost (policies vs BPMN copies)
- fault impact

## 9) Summary (One Line)

**WMC = a multi-tenant workflow engine that keeps one BPMN and uses policies to inject tenant-specific services at runtime.**

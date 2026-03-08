package com.workflow.customengine.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.*;
import com.workflow.customengine.repository.*;
import com.workflow.customengine.trace.TraceContext;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowEngine {
    
    private final ProcessDefinitionRepository processDefRepository;
    private final ProcessInstanceRepository processInstanceRepository;
    private final UserTaskRepository userTaskRepository;
    private final ActivityDefinitionRepository activityDefRepository;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;
    private final InjectionPolicyService injectionPolicyService;
    private final MeterRegistry meterRegistry;
    
    private static final String WORKFLOW_EVENTS_EXCHANGE = "workflow.events";

    private Counter processStartedCounter() {
        return meterRegistry.counter("wmc.process.instances.count", "status", "started");
    }

    private Counter processCompletedCounter() {
        return meterRegistry.counter("wmc.process.instances.count", "status", "completed");
    }
    
    @Transactional
    public ProcessInstance startProcess(String processKey, String tenantId, 
                                       String businessKey, Map<String, Object> variables,
                                       String startedBy) {
        log.info("Starting process: key={}, tenant={}", processKey, tenantId);
        
        // Find process definition (try specific tenant first, then fall back to wildcard "*")
        ProcessDefinition processDef = processDefRepository
            .findByProcessKeyAndTenantIdAndActiveTrue(processKey, tenantId)
            .or(() -> processDefRepository.findByProcessKeyAndTenantIdAndActiveTrue(processKey, "*"))
            .orElseThrow(() -> new RuntimeException("Process definition not found: " + processKey + " for tenant: " + tenantId));
        
        // Find start event
        ActivityDefinition startActivity = activityDefRepository
            .findByProcessDefinitionIdAndActivityType(processDef.getId(), ActivityDefinition.ActivityType.START_EVENT)
            .stream()
            .findFirst()
            .orElseThrow(() -> new RuntimeException("No start event found"));
        
        // Create process instance
        ProcessInstance instance = new ProcessInstance();
        instance.setProcessDefinitionId(processDef.getId());
        instance.setProcessKey(processKey);
        instance.setTenantId(tenantId);
        instance.setBusinessKey(businessKey);
        instance.setCurrentActivityId(startActivity.getNextActivityId());
        instance.setState(ProcessInstance.ProcessState.RUNNING);
        instance.setStartedBy(startedBy);
        String traceId = TraceContext.ensureTraceId();
        try {
            instance.getVariables().put("_traceId", objectMapper.writeValueAsString(traceId));
        } catch (Exception ignored) {
            instance.getVariables().put("_traceId", traceId);
        }
        
        // Store variables as JSON strings
        if (variables != null) {
            final ProcessInstance finalInstance = instance;
            variables.forEach((key, value) -> {
                try {
                    finalInstance.getVariables().put(key, objectMapper.writeValueAsString(value));
                } catch (Exception e) {
                    finalInstance.getVariables().put(key, value.toString());
                }
            });
        }
        
        instance = processInstanceRepository.save(instance);
        processStartedCounter().increment();
        
        // Execute first activity
        executeActivity(instance);
        
        return instance;
    }
    
    @Transactional
    public void executeActivity(ProcessInstance instance) {
        if (instance.getState() != ProcessInstance.ProcessState.RUNNING) {
            log.warn("Cannot execute activity - instance not in RUNNING state: {}", instance.getId());
            return;
        }
        
        ActivityDefinition activity = activityDefRepository
            .findByProcessDefinitionIdAndActivityId(instance.getProcessDefinitionId(), instance.getCurrentActivityId())
            .orElseThrow(() -> new RuntimeException("Activity not found: " + instance.getCurrentActivityId()));
        
        log.info("Executing activity: {} ({})", activity.getActivityName(), activity.getActivityType());
        
        try {
            // PRE-ACTIVITY INJECTION POINT
            injectionPolicyService.executeInjections(instance, activity.getActivityId(), InjectionPolicy.InjectionPoint.BEFORE);
            
            switch (activity.getActivityType()) {
                case SERVICE_TASK -> executeServiceTask(instance, activity);
                case RECEIVE_TASK -> executeReceiveTask(instance, activity);
                case USER_TASK -> executeUserTask(instance, activity);
                case EXCLUSIVE_GATEWAY -> executeGateway(instance, activity);
                case END_EVENT -> executeEndEvent(instance);
                default -> log.warn("Unknown activity type: {}", activity.getActivityType());
            }
            
            // POST-ACTIVITY INJECTION POINT
            injectionPolicyService.executeInjections(instance, activity.getActivityId(), InjectionPolicy.InjectionPoint.AFTER);
            
        } catch (Exception e) {
            log.error("Activity execution failed: {}", e.getMessage(), e);
            
            try {
                // ERROR INJECTION POINT
                injectionPolicyService.executeInjections(instance, activity.getActivityId(), InjectionPolicy.InjectionPoint.ON_ERROR);
            } catch (Exception onErrorException) {
                log.error("ON_ERROR injection also failed: {}", onErrorException.getMessage(), onErrorException);
            }
            
            instance.setState(ProcessInstance.ProcessState.FAILED);
            instance.setEndTime(Instant.now());
            processInstanceRepository.save(instance);
            throw e;
        }
    }
    
    private void executeServiceTask(ProcessInstance instance, ActivityDefinition activity) {
        String routingKey = resolveRoutingKey(activity);
        log.info("Publishing message: routingKey={}", routingKey);
        
        // Build message payload
        Map<String, Object> message = Map.of(
            "processInstanceId", instance.getId(),
            "tenantId", instance.getTenantId(),
            "activityId", activity.getActivityId(),
            "variables", instance.getVariables()
        );
        
        outboxService.enqueue(
            "WORKFLOW_ACTIVITY_EVENT",
            WORKFLOW_EVENTS_EXCHANGE,
            routingKey,
            message,
            Map.of(
                "processInstanceId", instance.getId(),
                "tenantId", instance.getTenantId(),
                TraceContext.TRACE_ID_HEADER, resolveTraceId(instance)
            )
        );
        
        // Move to next activity
        if (activity.getNextActivityId() != null) {
            instance.setCurrentActivityId(activity.getNextActivityId());
            processInstanceRepository.save(instance);
            executeActivity(instance);
        }
    }
    
    private void executeReceiveTask(ProcessInstance instance, ActivityDefinition activity) {
        log.info("Waiting at receive task: {}", activity.getActivityName());
        
        // Set state to WAITING
        instance.setState(ProcessInstance.ProcessState.WAITING);
        processInstanceRepository.save(instance);
        
        // Process will be continued by external message via continueProcess()
    }
    
    private void executeUserTask(ProcessInstance instance, ActivityDefinition activity) {
        log.info("Creating user task: {}", activity.getActivityName());
        
        // Create user task
        UserTask task = new UserTask();
        task.setProcessInstanceId(instance.getId());
        task.setActivityId(activity.getActivityId());
        task.setName(activity.getActivityName());
        task.setAssignee(evaluateExpression(activity.getAssignee(), instance));
        task.setTenantId(instance.getTenantId());
        task.setState(UserTask.TaskState.CREATED);
        userTaskRepository.save(task);
        
        // Set instance to WAITING
        instance.setState(ProcessInstance.ProcessState.WAITING);
        processInstanceRepository.save(instance);
    }
    
    private void executeGateway(ProcessInstance instance, ActivityDefinition activity) {
        log.info("Evaluating gateway: {}", activity.getActivityName());
        
        // Evaluate condition
        boolean conditionResult = evaluateCondition(activity.getCondition(), instance);
        
        String nextActivityId = conditionResult ? 
            activity.getNextActivityId() : 
            activity.getAlternativeActivityId();
        
        if (nextActivityId != null) {
            instance.setCurrentActivityId(nextActivityId);
            processInstanceRepository.save(instance);
            executeActivity(instance);
        }
    }
    
    private void executeEndEvent(ProcessInstance instance) {
        log.info("Process completed: {}", instance.getId());
        
        instance.setState(ProcessInstance.ProcessState.COMPLETED);
        instance.setEndTime(Instant.now());
        processInstanceRepository.save(instance);
        processCompletedCounter().increment();

        if (instance.getStartTime() != null && instance.getEndTime() != null) {
            long durationMs = Duration.between(instance.getStartTime(), instance.getEndTime()).toMillis();
            Timer.builder("wmc.process.instance.duration")
                .description("End-to-end process duration")
                .tag("tenantId", instance.getTenantId())
                .tag("processKey", instance.getProcessKey())
                .register(meterRegistry)
                .record(Math.max(durationMs, 0), TimeUnit.MILLISECONDS);
        }
    }
    
    @Transactional
    public void continueProcess(String processInstanceId, Map<String, Object> variables) {
        ProcessInstance instance = processInstanceRepository.findById(processInstanceId)
            .orElseThrow(() -> new RuntimeException("Process instance not found: " + processInstanceId));
        
        if (instance.getState() != ProcessInstance.ProcessState.WAITING) {
            log.warn("Cannot continue - instance not in WAITING state");
            return;
        }
        
        // Add new variables
        if (variables != null) {
            variables.forEach((key, value) -> {
                try {
                    instance.getVariables().put(key, objectMapper.writeValueAsString(value));
                } catch (Exception e) {
                    instance.getVariables().put(key, value.toString());
                }
            });
        }
        
        // Get current activity and move to next
        ActivityDefinition currentActivity = activityDefRepository
            .findByProcessDefinitionIdAndActivityId(instance.getProcessDefinitionId(), instance.getCurrentActivityId())
            .orElseThrow(() -> new RuntimeException("Current activity not found: " + instance.getCurrentActivityId()));
        
        if (currentActivity.getNextActivityId() != null) {
            instance.setCurrentActivityId(currentActivity.getNextActivityId());
            instance.setState(ProcessInstance.ProcessState.RUNNING);
            processInstanceRepository.save(instance);
            executeActivity(instance);
        }
    }
    
    @Transactional
    public void completeUserTask(String taskId, Map<String, Object> variables, String completedBy) {
        UserTask task = userTaskRepository.findById(taskId)
            .orElseThrow(() -> new RuntimeException("Task not found: " + taskId));
        
        if (task.getState() != UserTask.TaskState.CREATED) {
            throw new RuntimeException("Task already completed");
        }
        
        task.setState(UserTask.TaskState.COMPLETED);
        task.setCompletedAt(Instant.now());
        task.setCompletedBy(completedBy);
        userTaskRepository.save(task);
        
        // Continue process
        continueProcess(task.getProcessInstanceId(), variables);
    }
    
    private String evaluateExpression(String expression, ProcessInstance instance) {
        if (expression == null || !expression.startsWith("${")) {
            return expression;
        }
        
        // Simple variable replacement: ${varName} -> value
        String varName = expression.substring(2, expression.length() - 1);
        String value = instance.getVariables().get(varName);
        
        try {
            return objectMapper.readValue(value, String.class);
        } catch (Exception e) {
            return value;
        }
    }
    
    private boolean evaluateCondition(String condition, ProcessInstance instance) {
        if (condition == null) {
            return true;
        }
        
        // Simple condition evaluator: ${var == value}
        // Example: ${budgetValid == true}
        try {
            String cleaned = condition.replace("${", "").replace("}", "").trim();
            String[] parts = cleaned.split("==");
            
            if (parts.length == 2) {
                String varName = parts[0].trim();
                String expectedValue = parts[1].trim();
                
                String actualValue = instance.getVariables().get(varName);
                if (actualValue != null) {
                    Object value = objectMapper.readValue(actualValue, Object.class);
                    
                    if (expectedValue.equals("true")) {
                        return Boolean.TRUE.equals(value);
                    } else if (expectedValue.equals("false")) {
                        return Boolean.FALSE.equals(value);
                    } else {
                        return expectedValue.equals(value.toString());
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error evaluating condition: {}", condition, e);
        }
        
        return false;
    }

    private String resolveTraceId(ProcessInstance instance) {
        String fromContext = TraceContext.currentTraceId();
        if (fromContext != null && !fromContext.isBlank()) {
            return fromContext;
        }
        String raw = instance.getVariables().get("_traceId");
        if (raw == null || raw.isBlank()) {
            return TraceContext.ensureTraceId();
        }
        try {
            return objectMapper.readValue(raw, String.class);
        } catch (Exception ignored) {
            return raw;
        }
    }

    private String resolveRoutingKey(ActivityDefinition activity) {
        if (activity.getRoutingKey() != null && !activity.getRoutingKey().isBlank()) {
            return activity.getRoutingKey();
        }
        // Fallback to deterministic key when BPMN activity has no explicit routingKey.
        return "workflow.activity." + activity.getActivityId();
    }
}

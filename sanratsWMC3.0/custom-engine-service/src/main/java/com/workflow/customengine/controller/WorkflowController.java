package com.workflow.customengine.controller;

import com.workflow.customengine.dto.ProcessInstanceDetailsResponse;
import com.workflow.customengine.model.*;
import com.workflow.customengine.repository.*;
import com.workflow.customengine.service.WorkflowEngine;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class WorkflowController {
    
    private final WorkflowEngine workflowEngine;
    private final ProcessInstanceRepository processInstanceRepository;
    private final UserTaskRepository userTaskRepository;
    private final ProcessDefinitionRepository processDefinitionRepository;
    private final ActivityDefinitionRepository activityDefinitionRepository;
    private final InjectionExecutionRepository injectionExecutionRepository;
    private final InjectionPolicyRepository injectionPolicyRepository;
    
    // Tenant-based endpoints for frontend
    
    @GetMapping("/tenants/{tenantId}/processes")
    public ResponseEntity<?> listProcesses(@PathVariable String tenantId, HttpServletRequest request) {
        ensureTenantAccess(tenantId, request);
        log.info("ðŸ“‹ Listing processes for tenant: {}", tenantId);
        
        try {
            List<ProcessDefinition> processes = processDefinitionRepository.findAll()
                .stream()
                .filter(p -> p.getTenantId().equals(tenantId) || p.getTenantId().equals("*"))
                .filter(ProcessDefinition::isActive)
                .collect(Collectors.toList());
            
            List<Map<String, Object>> response = processes.stream().map(p -> {
                Map<String, Object> map = new HashMap<>();
                map.put("deploymentId", p.getId());
                map.put("processDefinitionId", p.getId());
                map.put("processDefinitionKey", p.getProcessKey());
                map.put("processDefinitionName", p.getName());
                map.put("processName", p.getName());
                map.put("version", p.getVersion());
                map.put("category", p.getDescription());
                map.put("deploymentTime", p.getCreatedAt());
                return map;
            }).collect(Collectors.toList());
            
            log.info("âœ… Found {} processes for tenant {}", response.size(), tenantId);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("âŒ Failed to list processes", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
    
    @PostMapping("/tenants/{tenantId}/process/start")
    public ResponseEntity<?> startProcessForTenant(
            @PathVariable String tenantId,
            @RequestBody StartProcessRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(value = "username", required = false) String username) {
        ensureTenantAccess(tenantId, httpRequest);
        log.info("ðŸš€ Starting process {} for tenant: {}", request.getProcessKey(), tenantId);
        
        try {
            String startedBy = username != null ? username : "user";
            
            ProcessInstance instance = workflowEngine.startProcess(
                request.getProcessKey(),
                tenantId,
                request.businessKey,
                request.variables != null ? request.variables : Map.of(),
                startedBy
            );
            
            Map<String, Object> response = new HashMap<>();
            response.put("processInstanceId", instance.getId());
            response.put("processDefinitionKey", instance.getProcessKey());
            response.put("state", instance.getState());
            response.put("currentActivity", instance.getCurrentActivityId());
            response.put("businessKey", instance.getBusinessKey());
            response.put("tenantId", instance.getTenantId());
            response.put("startedAt", instance.getStartTime());
            
            log.info("âœ… Process instance started: {} ({})", instance.getId(), instance.getState());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("âŒ Failed to start process: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Failed to start process",
                "message", e.getMessage()
            ));
        }
    }
    
    @GetMapping("/tenants/{tenantId}/instances")
    public ResponseEntity<?> getInstancesForTenant(
            @PathVariable String tenantId,
            @RequestParam(required = false) String status,
            HttpServletRequest request) {
        ensureTenantAccess(tenantId, request);
        log.info("ðŸ“Š Getting instances for tenant: {} with status: {}", tenantId, status);
        
        try {
            List<ProcessInstance> instances = status != null ?
                processInstanceRepository.findByTenantIdAndState(tenantId, ProcessInstance.ProcessState.valueOf(status.toUpperCase())) :
                processInstanceRepository.findByTenantId(tenantId);
            
            // Convert to response format for frontend compatibility
            List<Map<String, Object>> response = instances.stream().map(instance -> {
                Map<String, Object> map = new HashMap<>();
                map.put("processInstanceId", instance.getId());
                map.put("processDefinitionKey", instance.getProcessKey());
                map.put("businessKey", instance.getBusinessKey());
                map.put("status", instance.getState().toString());
                map.put("startTime", instance.getStartTime());
                map.put("currentActivity", instance.getCurrentActivityId());
                return map;
            }).collect(Collectors.toList());
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to get instances", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
    
    @GetMapping("/tenants/{tenantId}/instances/{instanceId}")
    public ResponseEntity<?> getInstanceDetailsForTenant(
            @PathVariable String tenantId,
            @PathVariable String instanceId,
            HttpServletRequest request) {
        ensureTenantAccess(tenantId, request);
        log.info("ðŸ“Š Getting instance details for: {} (tenant: {})", instanceId, tenantId);
        
        try {
            ProcessInstance instance = processInstanceRepository.findById(instanceId)
                .orElseThrow(() -> new RuntimeException("Process instance not found: " + instanceId));
            
            // Verify tenant access
            if (!instance.getTenantId().equals(tenantId)) {
                return ResponseEntity.status(403).body(Map.of("error", "Access denied to this instance"));
            }
            
            // Get process definition
            ProcessDefinition processDef = processDefinitionRepository.findById(instance.getProcessDefinitionId())
                .orElseThrow(() -> new RuntimeException("Process definition not found"));
            
            // Get all activities for this process
            List<ActivityDefinition> activityDefs = activityDefinitionRepository.findByProcessDefinitionId(instance.getProcessDefinitionId());
            
            // Get injection executions for this instance to count injections per activity
            // Note: InjectionExecution doesn't store activityId directly, we need to join with policy
            List<InjectionExecution> injections = injectionExecutionRepository.findByProcessInstanceId(instanceId);
            
            // Get policies to map execution to activity
            List<InjectionPolicy> policies = injectionPolicyRepository.findByTenantIdAndProcessKeyAndActiveTrue(tenantId, instance.getProcessKey());
            Map<String, String> policyToActivityMap = policies.stream()
                .collect(Collectors.toMap(InjectionPolicy::getId, InjectionPolicy::getActivityId));
            
            // Count injections per activity
            Map<String, Long> injectionCountByActivity = injections.stream()
                .filter(inj -> policyToActivityMap.containsKey(inj.getPolicyId()))
                .collect(Collectors.groupingBy(inj -> policyToActivityMap.get(inj.getPolicyId()), Collectors.counting()));
            
            // Get user tasks to determine which user task activities were executed
            List<UserTask> userTasks = userTaskRepository.findByProcessInstanceId(instanceId);
            Map<String, UserTask.TaskState> userTaskStates = userTasks.stream()
                .collect(Collectors.toMap(UserTask::getActivityId, UserTask::getState, (state1, state2) -> state1));
            
            // Get current activity ID
            String currentActivityId = instance.getCurrentActivityId();
            
            // Build execution path by traversing from start to current activity
            Set<String> executedActivityIds = new HashSet<>();
            executedActivityIds.add(currentActivityId); // Current activity
            
            // Trace backwards from current to start to find all executed activities
            String traceActivityId = currentActivityId;
            Set<String> visited = new HashSet<>();
            while (traceActivityId != null && !visited.contains(traceActivityId)) {
                visited.add(traceActivityId);
                executedActivityIds.add(traceActivityId);
                
                // Find activities that point to this one
                final String targetId = traceActivityId;
                Optional<ActivityDefinition> previousActivity = activityDefs.stream()
                    .filter(a -> targetId.equals(a.getNextActivityId()) || targetId.equals(a.getAlternativeActivityId()))
                    .findFirst();
                
                traceActivityId = previousActivity.map(ActivityDefinition::getActivityId).orElse(null);
            }
            
            // Build a map for quick activity lookup
            Map<String, ActivityDefinition> activityDefMap = activityDefs.stream()
                .collect(Collectors.toMap(ActivityDefinition::getActivityId, a -> a));
            
            // Build execution sequence by following the flow from start event
            List<String> executionSequence = new ArrayList<>();
            ActivityDefinition startActivity = activityDefs.stream()
                .filter(a -> a.getActivityType() == ActivityDefinition.ActivityType.START_EVENT)
                .findFirst()
                .orElse(null);
            
            if (startActivity != null) {
                Set<String> visitedForSequence = new HashSet<>();
                String sequenceActivityId = startActivity.getActivityId();
                
                while (sequenceActivityId != null && !visitedForSequence.contains(sequenceActivityId)) {
                    visitedForSequence.add(sequenceActivityId);
                    executionSequence.add(sequenceActivityId);
                    
                    ActivityDefinition currentDef = activityDefMap.get(sequenceActivityId);
                    if (currentDef == null) break;
                    
                    // For gateways, follow the path that was actually taken (in executedActivityIds)
                    if (currentDef.getActivityType() == ActivityDefinition.ActivityType.EXCLUSIVE_GATEWAY) {
                        String nextId = currentDef.getNextActivityId();
                        String altId = currentDef.getAlternativeActivityId();
                        
                        // Choose the path that was executed
                        if (nextId != null && executedActivityIds.contains(nextId)) {
                            sequenceActivityId = nextId;
                        } else if (altId != null && executedActivityIds.contains(altId)) {
                            sequenceActivityId = altId;
                        } else {
                            // If neither path taken yet, show both branches
                            if (nextId != null) executionSequence.add(nextId);
                            if (altId != null && !nextId.equals(altId)) executionSequence.add(altId);
                            break;
                        }
                    } else {
                        sequenceActivityId = currentDef.getNextActivityId();
                    }
                }
                
                // Add any remaining activities not in the sequence (alternative paths, end events)
                activityDefs.stream()
                    .map(ActivityDefinition::getActivityId)
                    .filter(id -> !executionSequence.contains(id))
                    .forEach(executionSequence::add);
            }
            
            // Build activity timeline with proper status, sorted by execution order
            List<ProcessInstanceDetailsResponse.ActivityInstanceInfo> activities = executionSequence.stream()
                .map(activityId -> activityDefMap.get(activityId))
                .filter(activityDef -> activityDef != null)
                .map(activityDef -> {
                    String activityId = activityDef.getActivityId();
                    String activityStatus;
                    
                    // Determine status based on execution evidence
                    if (activityId.equals(currentActivityId)) {
                        activityStatus = "ACTIVE";
                    } else if (activityDef.getActivityType() == ActivityDefinition.ActivityType.START_EVENT) {
                        activityStatus = "COMPLETED";
                    } else if (executedActivityIds.contains(activityId)) {
                        activityStatus = "COMPLETED";
                    } else if (injectionCountByActivity.containsKey(activityId) && injectionCountByActivity.get(activityId) > 0) {
                        activityStatus = "COMPLETED";
                    } else if (userTaskStates.containsKey(activityId)) {
                        UserTask.TaskState taskState = userTaskStates.get(activityId);
                        activityStatus = taskState == UserTask.TaskState.COMPLETED ? "COMPLETED" : "ACTIVE";
                    } else if (instance.getState() == ProcessInstance.ProcessState.COMPLETED || 
                               instance.getState() == ProcessInstance.ProcessState.FAILED) {
                        activityStatus = "SKIPPED";
                    } else {
                        activityStatus = "PENDING";
                    }
                    
                    return ProcessInstanceDetailsResponse.ActivityInstanceInfo.builder()
                        .activityId(activityDef.getActivityId())
                        .activityName(activityDef.getActivityName())
                        .activityType(activityDef.getActivityType().toString())
                        .status(activityStatus)
                        .injectionCount(injectionCountByActivity.getOrDefault(activityDef.getActivityId(), 0L).intValue())
                        .build();
                })
                .collect(Collectors.toList());
            
            // Calculate duration
            Long durationMillis = null;
            if (instance.getEndTime() != null) {
                durationMillis = Duration.between(instance.getStartTime(), instance.getEndTime()).toMillis();
            } else {
                durationMillis = Duration.between(instance.getStartTime(), java.time.Instant.now()).toMillis();
            }
            
            // Convert variables from Map<String, String> to Map<String, Object>
            Map<String, Object> variables = new HashMap<>();
            if (instance.getVariables() != null) {
                instance.getVariables().forEach((key, value) -> {
                    // Try to parse JSON values
                    try {
                        if (value.startsWith("{") || value.startsWith("[")) {
                            variables.put(key, value); // Keep as string for JSON
                        } else if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
                            variables.put(key, Boolean.parseBoolean(value));
                        } else {
                            try {
                                variables.put(key, Double.parseDouble(value));
                            } catch (NumberFormatException e) {
                                variables.put(key, value); // Keep as string
                            }
                        }
                    } catch (Exception e) {
                        variables.put(key, value);
                    }
                });
            }
            
            ProcessInstanceDetailsResponse response = ProcessInstanceDetailsResponse.builder()
                .processInstanceId(instance.getId())
                .processDefinitionKey(instance.getProcessKey())
                .processDefinitionName(processDef.getName())
                .businessKey(instance.getBusinessKey())
                .startTime(instance.getStartTime())
                .endTime(instance.getEndTime())
                .durationInMillis(durationMillis)
                .status(instance.getState().toString())
                .tenantId(instance.getTenantId())
                .currentActivityId(instance.getCurrentActivityId())
                .activities(activities)
                .variables(variables)
                .build();
            
            log.info("âœ… Instance details retrieved: {} activities, {} injections", 
                activities.size(), injections.size());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("âŒ Failed to get instance details: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
    
    @GetMapping("/tenants/{tenantId}/tasks")
    public ResponseEntity<?> getTasksForTenant(
            @PathVariable String tenantId,
            HttpServletRequest request,
            @RequestAttribute(value = "username", required = false) String username) {
        ensureTenantAccess(tenantId, request);
        log.info("ðŸ“ Getting tasks for tenant: {} (user: {})", tenantId, username);
        
        try {
            // Always query by tenantId for tenant-based endpoint, not by assignee
            // This shows all tasks for the tenant, regardless of assignment
            List<UserTask> tasks = userTaskRepository.findByTenantIdAndState(tenantId, UserTask.TaskState.CREATED);
            
            // Convert to frontend-compatible format
            List<Map<String, Object>> response = tasks.stream().map(task -> {
                Map<String, Object> taskMap = new HashMap<>();
                taskMap.put("taskId", task.getId());
                taskMap.put("taskName", task.getName());
                taskMap.put("taskDefinitionKey", task.getActivityId());
                taskMap.put("processInstanceId", task.getProcessInstanceId());
                taskMap.put("assignee", task.getAssignee());
                taskMap.put("createTime", task.getCreatedAt());
                
                // Convert variables from Map<String, String> to Map<String, Object>
                Map<String, Object> variables = new HashMap<>();
                if (task.getVariables() != null) {
                    task.getVariables().forEach((key, value) -> {
                        try {
                            // Try to parse as number
                            variables.put(key, Double.parseDouble(value));
                        } catch (NumberFormatException e1) {
                            // Try to parse as boolean
                            if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
                                variables.put(key, Boolean.parseBoolean(value));
                            } else {
                                variables.put(key, value);
                            }
                        }
                    });
                }
                taskMap.put("variables", variables);
                
                return taskMap;
            }).collect(Collectors.toList());
            
            log.info("âœ… Found {} tasks for tenant {}", response.size(), tenantId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to get tasks", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
    
    @PostMapping("/tenants/{tenantId}/tasks/{taskId}/complete")
    public ResponseEntity<?> completeTaskForTenant(
            @PathVariable String tenantId,
            @PathVariable String taskId,
            @RequestBody(required = false) Map<String, Object> variables,
            HttpServletRequest request,
            @RequestAttribute(value = "username", required = false) String username) {
        ensureTenantAccess(tenantId, request);
        String completedBy = username != null ? username : "user";
        log.info("âœ”ï¸ Completing task {} for tenant {} by {}", taskId, tenantId, completedBy);
        
        try {
            workflowEngine.completeUserTask(taskId, variables, completedBy);
            return ResponseEntity.ok(Map.of("message", "Task completed successfully"));
        } catch (Exception e) {
            log.error("Failed to complete task", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
    
    // Legacy endpoints for backward compatibility
    
    @PostMapping("/workflow/start")
    public ResponseEntity<?> startProcess(@RequestBody StartProcessRequest request) {
        log.info("Starting process: {}", request.getProcessKey());
        
        try {
            ProcessInstance instance = workflowEngine.startProcess(
                request.getProcessKey(),
                request.tenantId,
                request.businessKey,
                request.variables,
                request.startedBy
            );
            
            return ResponseEntity.ok(Map.of(
                "processInstanceId", instance.getId(),
                "state", instance.getState(),
                "currentActivity", instance.getCurrentActivityId()
            ));
        } catch (Exception e) {
            log.error("Failed to start process", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
    
    @GetMapping("/workflow/instances")
    public ResponseEntity<List<ProcessInstance>> getInstances(
            @RequestParam String tenantId) {
        return ResponseEntity.ok(processInstanceRepository.findByTenantId(tenantId));
    }
    
    @GetMapping("/workflow/instances/{id}")
    public ResponseEntity<ProcessInstance> getInstance(@PathVariable String id) {
        return processInstanceRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
    
    @GetMapping("/workflow/tasks")
    public ResponseEntity<List<UserTask>> getTasks(
            @RequestParam String tenantId,
            @RequestParam(required = false) String assignee) {
        
        List<UserTask> tasks = assignee != null ?
            userTaskRepository.findByAssigneeAndState(assignee, UserTask.TaskState.CREATED) :
            userTaskRepository.findByTenantIdAndState(tenantId, UserTask.TaskState.CREATED);
        
        return ResponseEntity.ok(tasks);
    }
    
    @PostMapping("/workflow/tasks/{taskId}/complete")
    public ResponseEntity<?> completeTask(
            @PathVariable String taskId,
            @RequestBody(required = false) Map<String, Object> variables,
            @RequestParam String completedBy) {
        
        try {
            workflowEngine.completeUserTask(taskId, variables, completedBy);
            return ResponseEntity.ok(Map.of("message", "Task completed successfully"));
        } catch (Exception e) {
            log.error("Failed to complete task", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── Process + Activity discovery endpoints (used by PolicyManagement UI) ───

    @GetMapping("/processes")
    public ResponseEntity<?> listAllProcesses() {
        log.info("Listing all active process definitions");
        try {
            List<Map<String, Object>> response = processDefinitionRepository.findAll()
                .stream()
                .filter(ProcessDefinition::isActive)
                .map(p -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("processKey", p.getProcessKey());
                    map.put("processName", p.getName());
                    map.put("tenantId", p.getTenantId());
                    map.put("version", p.getVersion());
                    map.put("description", p.getDescription());
                    return map;
                })
                .collect(Collectors.toList());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to list process definitions", e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/processes/{processKey}/activities")
    public ResponseEntity<?> listActivitiesForProcess(@PathVariable String processKey) {
        log.info("Listing activities for processKey: {}", processKey);
        try {
            // Prefer the shared "*" definition; fall back to any active definition with this key
            Optional<ProcessDefinition> processDef = processDefinitionRepository.findAll()
                .stream()
                .filter(p -> p.isActive() && processKey.equals(p.getProcessKey()))
                .min(Comparator.comparing(p -> "*".equals(p.getTenantId()) ? 0 : 1));

            if (processDef.isEmpty()) {
                return ResponseEntity.status(404).body(
                    Map.of("error", "Process definition '" + processKey + "' not found"));
            }

            List<Map<String, Object>> response = activityDefinitionRepository
                .findByProcessDefinitionId(processDef.get().getId())
                .stream()
                .map(a -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("activityId", a.getActivityId());
                    map.put("activityName", a.getActivityName());
                    map.put("activityType", a.getActivityType().name());
                    return map;
                })
                .collect(Collectors.toList());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to list activities for processKey: {}", processKey, e);
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private void ensureTenantAccess(String requestedTenantId, HttpServletRequest request) {
        String role = (String) request.getAttribute("role");
        if ("SUPER_ADMIN".equals(role)) {
            return;
        }
        String authenticatedTenantId = (String) request.getAttribute("tenantId");
        if (authenticatedTenantId == null || authenticatedTenantId.isBlank()) {
            throw new ResponseStatusException(FORBIDDEN, "Tenant context is required");
        }
        if (!authenticatedTenantId.equals(requestedTenantId)) {
            throw new ResponseStatusException(FORBIDDEN, "Cross-tenant access is not allowed");
        }
    }
    
    record StartProcessRequest(
        String processDefinitionKey,
        String processKey,
        String tenantId,
        String businessKey,
        Map<String, Object> variables,
        String startedBy
    ) {
        public String getProcessKey() {
            return processDefinitionKey != null ? processDefinitionKey : processKey;
        }
    }
}


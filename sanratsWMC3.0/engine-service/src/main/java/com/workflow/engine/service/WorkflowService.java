package com.workflow.engine.service;

import com.workflow.engine.context.TenantContext;
import com.workflow.engine.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.*;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.variable.api.history.HistoricVariableInstance;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Core workflow service for BPMN operations.
 * 
 * All operations are tenant-aware:
 * - Deployment stores tenant_id in process definition
 * - Process start uses tenant_id from context
 * - Task queries filter by tenant_id
 * 
 * Flowable's TenantProvider ensures tenant isolation automatically.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowService {
    
    private final RepositoryService repositoryService;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;
    
    /**
     * Deploy BPMN process for current tenant.
     * 
     * Lifecycle:
     * 1. Parse BPMN XML
     * 2. Validate against BPMN 2.0 schema
     * 3. Store in ACT_RE_PROCDEF with tenant_id
     * 4. Generate process definition ID
     */
    public DeploymentResponse deployProcess(DeploymentRequest request) {
        String tenantId = TenantContext.getTenantId();
        log.info("Deploying process '{}' for tenant: {}", request.getProcessName(), tenantId);
        
        Deployment deployment = repositoryService.createDeployment()
                .name(request.getProcessName())
                .category(request.getCategory())
                .tenantId(tenantId)
                .addString(request.getProcessName() + ".bpmn20.xml", request.getBpmnXml())
                .deploy();
        
        ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                .deploymentId(deployment.getId())
                .singleResult();
        
        log.info("Deployed process definition: {} (version {})", 
                processDefinition.getKey(), processDefinition.getVersion());
        
        return DeploymentResponse.builder()
                .deploymentId(deployment.getId())
                .processDefinitionId(processDefinition.getId())
                .processDefinitionKey(processDefinition.getKey())
                .processName(processDefinition.getName())
                .version(processDefinition.getVersion())
                .tenantId(deployment.getTenantId())
                .deploymentTime(toLocalDateTime(deployment.getDeploymentTime()))
                .build();
    }
    
    /**
     * List all deployed processes for current tenant.
     */
    public List<DeploymentResponse> listProcesses() {
        String tenantId = TenantContext.getTenantId();
        
        return repositoryService.createProcessDefinitionQuery()
                .processDefinitionTenantId(tenantId)
                .latestVersion()
                .list()
                .stream()
                .map(pd -> {
                    // Get deployment info
                    Deployment deployment = repositoryService.createDeploymentQuery()
                            .deploymentId(pd.getDeploymentId())
                            .singleResult();
                    
                    return DeploymentResponse.builder()
                            .deploymentId(pd.getDeploymentId())
                            .processDefinitionId(pd.getId())
                            .processDefinitionKey(pd.getKey())
                            .processDefinitionName(pd.getName())
                            .processName(pd.getName())
                            .version(pd.getVersion())
                            .category(pd.getCategory())
                            .tenantId(pd.getTenantId())
                            .deploymentTime(deployment != null ? toLocalDateTime(deployment.getDeploymentTime()) : null)
                            .build();
                })
                .collect(Collectors.toList());
    }
    
    /**
     * Start a process instance for current tenant.
     * 
     * Variables are stored in ACT_RU_VARIABLE with tenant_id.
     */
    public ProcessInstanceResponse startProcess(StartProcessRequest request) {
        String tenantId = TenantContext.getTenantId();
        log.info("Starting process '{}' for tenant: {}", request.getProcessDefinitionKey(), tenantId);
        
        ProcessInstance processInstance = runtimeService.createProcessInstanceBuilder()
                .processDefinitionKey(request.getProcessDefinitionKey())
                .businessKey(request.getBusinessKey())
                .tenantId(tenantId)
                .variables(request.getVariables())
                .start();
        
        log.info("Started process instance: {}", processInstance.getId());
        
        return ProcessInstanceResponse.builder()
                .processInstanceId(processInstance.getId())
                .processDefinitionId(processInstance.getProcessDefinitionId())
                .processDefinitionKey(processInstance.getProcessDefinitionKey())
                .businessKey(processInstance.getBusinessKey())
                .tenantId(processInstance.getTenantId())
                .startTime(toLocalDateTime(processInstance.getStartTime()))
                .suspended(processInstance.isSuspended())
                .ended(processInstance.isEnded())
                .build();
    }
    
    /**
     * Get all active tasks for current tenant.
     */
    public List<TaskResponse> getTasks() {
        String tenantId = TenantContext.getTenantId();
        
        List<Task> tasks = taskService.createTaskQuery()
                .taskTenantId(tenantId)
                .active()
                .list();
        
        return tasks.stream()
                .map(task -> {
                    Map<String, Object> variables = taskService.getVariables(task.getId());
                    
                    return TaskResponse.builder()
                            .taskId(task.getId())
                            .id(task.getId())  // Also set id for frontend compatibility
                            .taskName(task.getName())
                            .name(task.getName())  // Also set name for frontend compatibility
                            .taskDefinitionKey(task.getTaskDefinitionKey())
                            .processInstanceId(task.getProcessInstanceId())
                            .processDefinitionKey(task.getProcessDefinitionId())
                            .assignee(task.getAssignee())
                            .tenantId(task.getTenantId())
                            .createTime(toLocalDateTime(task.getCreateTime()))
                            .variables(variables)
                            .build();
                })
                .collect(Collectors.toList());
    }
    
    /**
     * Complete a task with variables.
     */
    public void completeTask(String taskId, Map<String, Object> variables) {
        log.info("Completing task: {}", taskId);
        taskService.complete(taskId, variables);
    }
    
    /**
     * Get all process instances (running and completed) for monitoring.
     */
    public List<ProcessInstanceResponse> getProcessInstances(String status) {
        String tenantId = TenantContext.getTenantId();
        
        if ("running".equalsIgnoreCase(status)) {
            return runtimeService.createProcessInstanceQuery()
                    .processInstanceTenantId(tenantId)
                    .list()
                    .stream()
                    .map(this::toProcessInstanceResponse)
                    .collect(Collectors.toList());
        } else if ("completed".equalsIgnoreCase(status)) {
            return historyService.createHistoricProcessInstanceQuery()
                    .processInstanceTenantId(tenantId)
                    .finished()
                    .orderByProcessInstanceEndTime()
                    .desc()
                    .list()
                    .stream()
                    .map(this::toProcessInstanceResponse)
                    .collect(Collectors.toList());
        } else {
            // All instances
            List<ProcessInstanceResponse> all = new ArrayList<>();
            
            // Add running
            all.addAll(runtimeService.createProcessInstanceQuery()
                    .processInstanceTenantId(tenantId)
                    .list()
                    .stream()
                    .map(this::toProcessInstanceResponse)
                    .collect(Collectors.toList()));
            
            // Add completed
            all.addAll(historyService.createHistoricProcessInstanceQuery()
                    .processInstanceTenantId(tenantId)
                    .finished()
                    .list()
                    .stream()
                    .map(this::toProcessInstanceResponse)
                    .collect(Collectors.toList()));
            
            return all.stream()
                    .sorted((a, b) -> b.getProcessInstanceId().compareTo(a.getProcessInstanceId()))
                    .collect(Collectors.toList());
        }
    }
    
    /**
     * Get detailed information about a specific process instance.
     */
    public ProcessInstanceDetailsResponse getProcessInstanceDetails(String processInstanceId) {
        String tenantId = TenantContext.getTenantId();
        
        // Get historic process instance
        HistoricProcessInstance historicInstance = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .processInstanceTenantId(tenantId)
                .singleResult();
        
        if (historicInstance == null) {
            throw new RuntimeException("Process instance not found: " + processInstanceId);
        }
        
        // Get activities
        List<HistoricActivityInstance> activities = historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();
        
        List<ProcessInstanceDetailsResponse.ActivityInstanceInfo> activityInfos = activities.stream()
                .filter(a -> !"sequenceFlow".equals(a.getActivityType()))
                .map(a -> {
                    Long duration = null;
                    if (a.getEndTime() != null && a.getStartTime() != null) {
                        duration = a.getEndTime().getTime() - a.getStartTime().getTime();
                    }
                    
                    String status = "COMPLETED";
                    if (a.getEndTime() == null) {
                        status = "ACTIVE";
                    }
                    
                    return ProcessInstanceDetailsResponse.ActivityInstanceInfo.builder()
                            .activityId(a.getActivityId())
                            .activityName(a.getActivityName())
                            .activityType(a.getActivityType())
                            .startTime(toLocalDateTime(a.getStartTime()))
                            .endTime(toLocalDateTime(a.getEndTime()))
                            .durationInMillis(duration)
                            .status(status)
                            .build();
                })
                .collect(Collectors.toList());
        
        // Get variables
        List<HistoricVariableInstance> variableInstances = historyService.createHistoricVariableInstanceQuery()
                .processInstanceId(processInstanceId)
                .list();
        
        Map<String, Object> variables = variableInstances.stream()
                .collect(Collectors.toMap(
                        HistoricVariableInstance::getVariableName,
                        HistoricVariableInstance::getValue
                ));
        
        // Calculate duration
        Long duration = null;
        if (historicInstance.getEndTime() != null && historicInstance.getStartTime() != null) {
            duration = historicInstance.getEndTime().getTime() - historicInstance.getStartTime().getTime();
        }
        
        // Determine status
        String status = "RUNNING";
        if (historicInstance.getEndTime() != null) {
            status = historicInstance.getDeleteReason() != null ? "FAILED" : "COMPLETED";
        }
        
        return ProcessInstanceDetailsResponse.builder()
                .processInstanceId(historicInstance.getId())
                .processDefinitionKey(historicInstance.getProcessDefinitionKey())
                .processDefinitionName(historicInstance.getProcessDefinitionName())
                .businessKey(historicInstance.getBusinessKey())
                .startTime(toLocalDateTime(historicInstance.getStartTime()))
                .endTime(toLocalDateTime(historicInstance.getEndTime()))
                .durationInMillis(duration)
                .status(status)
                .tenantId(historicInstance.getTenantId())
                .activities(activityInfos)
                .variables(variables)
                .build();
    }
    
    private ProcessInstanceResponse toProcessInstanceResponse(ProcessInstance pi) {
        return ProcessInstanceResponse.builder()
                .processInstanceId(pi.getId())
                .processDefinitionKey(pi.getProcessDefinitionKey())
                .processDefinitionName(pi.getProcessDefinitionName())
                .businessKey(pi.getBusinessKey())
                .tenantId(pi.getTenantId())
                .status("RUNNING")
                .build();
    }
    
    private ProcessInstanceResponse toProcessInstanceResponse(HistoricProcessInstance hpi) {
        return ProcessInstanceResponse.builder()
                .processInstanceId(hpi.getId())
                .processDefinitionKey(hpi.getProcessDefinitionKey())
                .processDefinitionName(hpi.getProcessDefinitionName())
                .businessKey(hpi.getBusinessKey())
                .tenantId(hpi.getTenantId())
                .status(hpi.getEndTime() != null ? "COMPLETED" : "RUNNING")
                .build();
    }
    
    private LocalDateTime toLocalDateTime(Date date) {
        return date != null ? 
                LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault()) : 
                null;
    }
}

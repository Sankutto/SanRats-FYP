package com.workflow.engine.controller;

import com.workflow.engine.dto.*;
import com.workflow.engine.service.WorkflowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for workflow operations.
 * 
 * All endpoints are tenant-aware via X-Tenant-ID header.
 * 
 * Example:
 * curl -H "X-Tenant-ID: company-a" \
 *      -X POST http://localhost:8080/api/tenants/company-a/deploy \
 *      -d '{"processName": "approval", "bpmnXml": "..."}'
 */
@Slf4j
@RestController
@RequestMapping("/api/tenants/{tenantId}")
@RequiredArgsConstructor
public class WorkflowController {
    
    private final WorkflowService workflowService;
    
    /**
     * Deploy BPMN process for tenant.
     */
    @PostMapping("/deploy")
    public ResponseEntity<DeploymentResponse> deployProcess(
            @PathVariable String tenantId,
            @Valid @RequestBody DeploymentRequest request) {
        
        log.info("Deployment request for tenant: {}", tenantId);
        DeploymentResponse response = workflowService.deployProcess(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    /**
     * List all processes for tenant.
     */
    @GetMapping("/processes")
    public ResponseEntity<List<DeploymentResponse>> listProcesses(@PathVariable String tenantId) {
        List<DeploymentResponse> processes = workflowService.listProcesses();
        return ResponseEntity.ok(processes);
    }
    
    /**
     * Start a process instance for tenant.
     */
    @PostMapping("/process/start")
    public ResponseEntity<ProcessInstanceResponse> startProcess(
            @PathVariable String tenantId,
            @Valid @RequestBody StartProcessRequest request) {
        
        log.info("Start process request for tenant: {}", tenantId);
        ProcessInstanceResponse response = workflowService.startProcess(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    /**
     * Get all active tasks for tenant.
     */
    @GetMapping("/tasks")
    public ResponseEntity<List<TaskResponse>> getTasks(@PathVariable String tenantId) {
        List<TaskResponse> tasks = workflowService.getTasks();
        return ResponseEntity.ok(tasks);
    }
    
    /**
     * Complete a task.
     */
    @PostMapping("/tasks/{taskId}/complete")
    public ResponseEntity<Void> completeTask(
            @PathVariable String tenantId,
            @PathVariable String taskId,
            @RequestBody(required = false) Map<String, Object> variables) {
        
        workflowService.completeTask(taskId, variables);
        return ResponseEntity.noContent().build();
    }
    
    /**
     * Get all process instances for monitoring.
     */
    @GetMapping("/instances")
    public ResponseEntity<List<ProcessInstanceResponse>> getProcessInstances(
            @PathVariable String tenantId,
            @RequestParam(required = false) String status) {
        
        List<ProcessInstanceResponse> instances = workflowService.getProcessInstances(status);
        return ResponseEntity.ok(instances);
    }
    
    /**
     * Get detailed information about a process instance.
     */
    @GetMapping("/instances/{instanceId}")
    public ResponseEntity<ProcessInstanceDetailsResponse> getProcessInstanceDetails(
            @PathVariable String tenantId,
            @PathVariable String instanceId) {
        
        ProcessInstanceDetailsResponse details = workflowService.getProcessInstanceDetails(instanceId);
        return ResponseEntity.ok(details);
    }
}

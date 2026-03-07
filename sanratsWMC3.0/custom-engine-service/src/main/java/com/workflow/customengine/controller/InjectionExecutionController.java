package com.workflow.customengine.controller;

import com.workflow.customengine.model.InjectionExecution;
import com.workflow.customengine.repository.InjectionExecutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/injections")
@RequiredArgsConstructor
public class InjectionExecutionController {
    
    private final InjectionExecutionRepository executionRepository;
    
    @GetMapping
    public List<InjectionExecution> getAllExecutions(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String processInstanceId,
            @RequestParam(required = false) InjectionExecution.ExecutionStatus status) {
        
        if (processInstanceId != null) {
            return executionRepository.findByProcessInstanceId(processInstanceId);
        }
        
        if (tenantId != null && status != null) {
            return executionRepository.findByTenantIdAndStatus(tenantId, status);
        }
        
        return executionRepository.findAll();
    }
}

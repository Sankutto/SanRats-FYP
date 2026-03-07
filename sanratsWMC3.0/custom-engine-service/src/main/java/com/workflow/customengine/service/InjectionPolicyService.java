package com.workflow.customengine.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.*;
import com.workflow.customengine.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InjectionPolicyService {
    
    private final InjectionPolicyRepository policyRepository;
    private final ServiceRegistryRepository serviceRegistryRepository;
    private final InjectionExecutionRepository executionRepository;
    private final ServiceInvoker serviceInvoker;
    private final ObjectMapper objectMapper;
    
    /**
     * Get all active injection policies for a specific activity
     */
    public List<InjectionPolicy> getPolicies(String tenantId, String processKey, 
                                            String activityId, InjectionPolicy.InjectionPoint point) {
        List<InjectionPolicy> policies = policyRepository
            .findByTenantIdAndProcessKeyAndActivityIdAndInjectionPointAndActiveTrue(
                tenantId, processKey, activityId, point);
        
        // Sort by priority (lower number = higher priority)
        return policies.stream()
            .sorted(Comparator.comparingInt(InjectionPolicy::getPriority))
            .collect(Collectors.toList());
    }
    
    /**
     * Execute all injected services for a given activity
     */
    @Transactional
    public void executeInjections(ProcessInstance instance, String activityId, 
                                  InjectionPolicy.InjectionPoint point) {
        
        List<InjectionPolicy> policies = getPolicies(
            instance.getTenantId(), 
            instance.getProcessKey(), 
            activityId, 
            point
        );
        
        if (policies.isEmpty()) {
            log.debug("No injection policies found for {}/{}/{}", 
                instance.getTenantId(), activityId, point);
            return;
        }
        
        log.info("🔧 Executing {} injections for activity {} ({})", 
            policies.size(), activityId, point);
        
        for (InjectionPolicy policy : policies) {
            // Check condition if specified
            if (policy.getCondition() != null) {
                boolean conditionMet = evaluateCondition(policy.getCondition(), instance);
                if (!conditionMet) {
                    log.debug("Skipping injection {} - condition not met", policy.getServiceKey());
                    continue;
                }
            }
            
            // Execute injection
            executeInjection(instance, policy);
        }
    }
    
    @Transactional
    public void executeInjection(ProcessInstance instance, InjectionPolicy policy) {
        // Create execution record
        InjectionExecution execution = new InjectionExecution();
        execution.setProcessInstanceId(instance.getId());
        execution.setPolicyId(policy.getId());
        execution.setServiceKey(policy.getServiceKey());
        execution.setTenantId(instance.getTenantId());
        execution.setStatus(InjectionExecution.ExecutionStatus.IN_PROGRESS);
        execution.getTraceContext().put("processKey", instance.getProcessKey());
        execution.getTraceContext().put("activityId", instance.getCurrentActivityId());
        execution = executionRepository.save(execution);
        
        try {
            // Find service in registry
            ServiceRegistry service = serviceRegistryRepository
                .findByServiceKeyAndActiveTrue(policy.getServiceKey())
                .orElseThrow(() -> new RuntimeException(
                    "Service not found in registry: " + policy.getServiceKey()));
            
            // Build request payload - flatten variables to root level
            Map<String, Object> request = new java.util.HashMap<>();
            request.put("processInstanceId", instance.getId());
            request.put("tenantId", instance.getTenantId());
            request.put("activityId", instance.getCurrentActivityId());
            request.put("injectionPolicy", policy.getServiceKey());
            
            // Flatten variables to root level for easier service consumption
            instance.getVariables().forEach((key, value) -> {
                try {
                    // Try to parse JSON values
                    Object parsedValue = objectMapper.readValue(value, Object.class);
                    request.put(key, parsedValue);
                } catch (Exception e) {
                    // If not JSON, use as-is
                    request.put(key, value);
                }
            });
            
            execution.setRequestPayload(objectMapper.writeValueAsString(request));
            executionRepository.save(execution);
            
            // Invoke service
            long startTime = System.currentTimeMillis();
            
            Map<String, Object> response = serviceInvoker.invoke(
                service, 
                request, 
                policy.getTimeoutMs(),
                policy.getMaxRetries()
            );
            
            long duration = System.currentTimeMillis() - startTime;
            
            // Record success
            execution.setStatus(InjectionExecution.ExecutionStatus.SUCCESS);
            execution.setResponsePayload(objectMapper.writeValueAsString(response));
            execution.setEndTime(LocalDateTime.now());
            execution.setDurationMs(duration);
            executionRepository.save(execution);
            
            // Merge response variables back into process
            if (response.containsKey("variables")) {
                Map<String, Object> newVars = (Map<String, Object>) response.get("variables");
                newVars.forEach((key, value) -> {
                    try {
                        instance.getVariables().put(key, objectMapper.writeValueAsString(value));
                    } catch (Exception e) {
                        instance.getVariables().put(key, value.toString());
                    }
                });
            }
            
            log.info("✅ Injection {} completed in {}ms", policy.getServiceKey(), duration);
            
        } catch (Exception e) {
            log.error("❌ Injection {} failed: {}", policy.getServiceKey(), e.getMessage(), e);
            
            execution.setStatus(InjectionExecution.ExecutionStatus.FAILED);
            execution.setErrorMessage(e.getMessage());
            execution.setEndTime(LocalDateTime.now());
            executionRepository.save(execution);
            
            // Decide: fail fast or continue?
            // For now, we log and continue (resilience)
        }
    }
    
    private boolean evaluateCondition(String condition, ProcessInstance instance) {
        // Simple condition evaluator (same as WorkflowEngine)
        try {
            String cleaned = condition.replace("${", "").replace("}", "").trim();
            
            // Handle comparisons: ${amount > 10000}
            if (cleaned.contains(">") || cleaned.contains("<") || cleaned.contains("==")) {
                String[] parts = cleaned.split("[><]=?|==");
                if (parts.length == 2) {
                    String varName = parts[0].trim();
                    String expectedValue = parts[1].trim();
                    
                    String actualValue = instance.getVariables().get(varName);
                    if (actualValue != null) {
                        Object value = objectMapper.readValue(actualValue, Object.class);
                        
                        if (cleaned.contains(">")) {
                            return Double.parseDouble(value.toString()) > Double.parseDouble(expectedValue);
                        } else if (cleaned.contains("<")) {
                            return Double.parseDouble(value.toString()) < Double.parseDouble(expectedValue);
                        } else if (cleaned.contains("==")) {
                            return value.toString().equals(expectedValue);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error evaluating condition: {}", condition, e);
        }
        
        return false;
    }
}

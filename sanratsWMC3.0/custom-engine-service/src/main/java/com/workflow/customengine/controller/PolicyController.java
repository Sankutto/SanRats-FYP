package com.workflow.customengine.controller;

import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/policies")
@RequiredArgsConstructor
public class PolicyController {
    
    private final InjectionPolicyRepository policyRepository;
    
    @GetMapping
    public List<InjectionPolicy> getAllPolicies(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String processKey) {
        
        if (tenantId != null && processKey != null) {
            return policyRepository.findByTenantIdAndProcessKeyAndActiveTrue(tenantId, processKey);
        }
        return policyRepository.findAll();
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<InjectionPolicy> getPolicy(@PathVariable String id) {
        return policyRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public InjectionPolicy createPolicy(@RequestBody InjectionPolicy policy) {
        return policyRepository.save(policy);
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<InjectionPolicy> updatePolicy(
            @PathVariable String id,
            @RequestBody InjectionPolicy policy) {
        
        return policyRepository.findById(id)
            .map(existing -> {
                policy.setId(id);
                return ResponseEntity.ok(policyRepository.save(policy));
            })
            .orElse(ResponseEntity.notFound().build());
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePolicy(@PathVariable String id) {
        return policyRepository.findById(id)
            .map(policy -> {
                policyRepository.delete(policy);
                return ResponseEntity.ok().<Void>build();
            })
            .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping("/{id}/deactivate")
    public ResponseEntity<InjectionPolicy> deactivatePolicy(@PathVariable String id) {
        return policyRepository.findById(id)
            .map(policy -> {
                policy.setActive(false);
                return ResponseEntity.ok(policyRepository.save(policy));
            })
            .orElse(ResponseEntity.notFound().build());
    }
}

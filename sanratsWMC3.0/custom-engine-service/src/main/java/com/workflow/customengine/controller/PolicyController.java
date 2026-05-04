package com.workflow.customengine.controller;

import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.model.PolicyAuditLog;
import com.workflow.customengine.model.ActivityDefinition;
import com.workflow.customengine.model.ProcessDefinition;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import com.workflow.customengine.repository.ActivityDefinitionRepository;
import com.workflow.customengine.repository.ProcessDefinitionRepository;
import com.workflow.customengine.repository.ServiceRegistryRepository;
import com.workflow.customengine.service.InjectionPolicyService;
import com.workflow.customengine.service.PolicyAuditService;
import com.workflow.customengine.service.PolicyGovernanceService;
import com.workflow.customengine.service.PolicyVersioningService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.time.Instant;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/policies")
@RequiredArgsConstructor
public class PolicyController {
    
    private final InjectionPolicyRepository policyRepository;
    private final InjectionPolicyService injectionPolicyService;
    private final PolicyAuditService policyAuditService;
    private final PolicyVersioningService policyVersioningService;
    private final PolicyGovernanceService policyGovernanceService;
    private final ActivityDefinitionRepository activityDefinitionRepository;
    private final ProcessDefinitionRepository processDefinitionRepository;
    private final ServiceRegistryRepository serviceRegistryRepository;
    
    @GetMapping
    public List<InjectionPolicy> getAllPolicies(
            HttpServletRequest request,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String processKey) {

        if (isSuperAdmin(request)) {
            if (tenantId != null && processKey != null) {
                return policyRepository.findByTenantIdAndProcessKeyAndActiveTrue(tenantId, processKey);
            }
            return policyRepository.findAll();
        }

        String authenticatedTenantId = requiredTenant(request);
        if (tenantId != null && !authenticatedTenantId.equals(tenantId)) {
            throw new ResponseStatusException(FORBIDDEN, "Cross-tenant policy access is not allowed");
        }

        String effectiveTenantId = tenantId != null ? tenantId : authenticatedTenantId;
        if (processKey != null) {
            return policyRepository.findByTenantIdAndProcessKeyAndActiveTrue(effectiveTenantId, processKey);
        }

        return policyRepository.findAll().stream()
            .filter(policy -> effectiveTenantId.equals(policy.getTenantId()))
            .collect(Collectors.toList());
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<InjectionPolicy> getPolicy(@PathVariable String id, HttpServletRequest request) {
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                return ResponseEntity.ok(policy);
            })
            .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public InjectionPolicy createPolicy(@RequestBody InjectionPolicy policy, HttpServletRequest request) {
        ensureCanAccessTenantPolicy(request, policy.getTenantId());
        if (policy.getLifecycleStatus() == null) {
            policy.setLifecycleStatus(InjectionPolicy.LifecycleStatus.DRAFT);
            policy.setActive(false);
        }
        InjectionPolicy created = policyRepository.save(policy);
        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.CREATED,
            created,
            actor(request),
            role(request),
            Map.of("createdPolicy", toPolicySnapshot(created))
        );
        injectionPolicyService.evictPolicyLookupCache();
        return created;
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<InjectionPolicy> updatePolicy(
            @PathVariable String id,
            @RequestBody InjectionPolicy policy,
            HttpServletRequest request) {
        
        return policyRepository.findById(id)
            .map(existing -> {
                ensureCanAccessTenantPolicy(request, existing.getTenantId());
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                InjectionPolicy updated = policyVersioningService.createVersionFromUpdate(
                    existing,
                    policy,
                    actor(request),
                    role(request)
                );
                injectionPolicyService.evictPolicyLookupCache();
                return ResponseEntity.ok(updated);
            })
            .orElse(ResponseEntity.notFound().build());
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePolicy(@PathVariable String id, HttpServletRequest request) {
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                policyAuditService.recordPolicyChange(
                    PolicyAuditService.PolicyAuditAction.DELETED,
                    policy,
                    actor(request),
                    role(request),
                    Map.of("deletedPolicy", toPolicySnapshot(policy))
                );
                policyRepository.delete(policy);
                injectionPolicyService.evictPolicyLookupCache();
                return ResponseEntity.ok().<Void>build();
            })
            .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping("/{id}/deactivate")
    public ResponseEntity<InjectionPolicy> deactivatePolicy(@PathVariable String id, HttpServletRequest request) {
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                policy.setActive(false);
                InjectionPolicy updated = policyRepository.save(policy);
                policyAuditService.recordPolicyChange(
                    PolicyAuditService.PolicyAuditAction.DEACTIVATED,
                    updated,
                    actor(request),
                    role(request),
                    Map.of("deactivatedPolicy", toPolicySnapshot(updated))
                );
                injectionPolicyService.evictPolicyLookupCache();
                return ResponseEntity.ok(updated);
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<InjectionPolicy> submitForApproval(@PathVariable String id, HttpServletRequest request) {
        requireAdminRole(request);
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                try {
                    InjectionPolicy updated = policyGovernanceService.submitForApproval(policy, actor(request), role(request));
                    injectionPolicyService.evictPolicyLookupCache();
                    return ResponseEntity.ok(updated);
                } catch (IllegalArgumentException ex) {
                    throw new ResponseStatusException(BAD_REQUEST, ex.getMessage());
                }
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<InjectionPolicy> approvePolicy(@PathVariable String id, HttpServletRequest request) {
        requireAdminRole(request);
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                try {
                    InjectionPolicy updated = policyGovernanceService.approve(policy, actor(request), role(request));
                    injectionPolicyService.evictPolicyLookupCache();
                    return ResponseEntity.ok(updated);
                } catch (IllegalArgumentException ex) {
                    throw new ResponseStatusException(BAD_REQUEST, ex.getMessage());
                }
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<InjectionPolicy> activatePolicy(@PathVariable String id, HttpServletRequest request) {
        requireAdminRole(request);
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                try {
                    InjectionPolicy updated = policyGovernanceService.activate(policy, actor(request), role(request));
                    injectionPolicyService.evictPolicyLookupCache();
                    return ResponseEntity.ok(updated);
                } catch (IllegalArgumentException ex) {
                    throw new ResponseStatusException(BAD_REQUEST, ex.getMessage());
                }
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/retire")
    public ResponseEntity<InjectionPolicy> retirePolicy(@PathVariable String id, HttpServletRequest request) {
        requireAdminRole(request);
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                try {
                    InjectionPolicy updated = policyGovernanceService.retire(policy, actor(request), role(request));
                    injectionPolicyService.evictPolicyLookupCache();
                    return ResponseEntity.ok(updated);
                } catch (IllegalArgumentException ex) {
                    throw new ResponseStatusException(BAD_REQUEST, ex.getMessage());
                }
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/versions")
    public ResponseEntity<List<InjectionPolicy>> getPolicyVersions(
            @PathVariable String id,
            HttpServletRequest request) {
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                if (policy.getPolicyKey() == null || policy.getPolicyKey().isBlank()) {
                    return ResponseEntity.ok(List.of(policy));
                }
                return ResponseEntity.ok(policyVersioningService.versions(policy.getPolicyKey()));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/rollback")
    public ResponseEntity<InjectionPolicy> rollbackPolicy(
            @PathVariable String id,
            @RequestParam Integer targetVersion,
            HttpServletRequest request) {
        return policyRepository.findById(id)
            .map(policy -> {
                ensureCanAccessTenantPolicy(request, policy.getTenantId());
                InjectionPolicy rolledBack;
                try {
                    rolledBack = policyVersioningService.rollback(
                        policy,
                        targetVersion,
                        actor(request),
                        role(request)
                    );
                } catch (IllegalArgumentException e) {
                    throw new ResponseStatusException(BAD_REQUEST, e.getMessage());
                }
                injectionPolicyService.evictPolicyLookupCache();
                return ResponseEntity.ok(rolledBack);
            })
            .orElse(ResponseEntity.notFound().build());
    }

    // ─── Validation endpoint ───────────────────────────────────────────────────

    @GetMapping("/validate")
    public ResponseEntity<?> validateTenantPolicies(
            HttpServletRequest request,
            @RequestParam String tenantId,
            @RequestParam String processKey) {

        requireAdminRole(request);
        ensureCanAccessTenantPolicy(request, tenantId);

        // Find process definition — prefer shared "*", fall back to any active match
        Optional<ProcessDefinition> processDef = processDefinitionRepository.findAll()
            .stream()
            .filter(p -> p.isActive() && processKey.equals(p.getProcessKey()))
            .min(Comparator.comparing(p -> "*".equals(p.getTenantId()) ? 0 : 1));

        if (processDef.isEmpty()) {
            Map<String, Object> notFound = new LinkedHashMap<>();
            notFound.put("tenantId", tenantId);
            notFound.put("processKey", processKey);
            notFound.put("valid", false);
            notFound.put("errors", List.of("Process definition '" + processKey + "' not found. Deploy the BPMN first."));
            notFound.put("warnings", List.of());
            notFound.put("activities", List.of());
            notFound.put("policies", List.of());
            return ResponseEntity.ok(notFound);
        }

        List<ActivityDefinition> activityDefs = activityDefinitionRepository
            .findByProcessDefinitionId(processDef.get().getId());

        Set<String> activityIdSet = activityDefs.stream()
            .map(ActivityDefinition::getActivityId)
            .collect(Collectors.toSet());

        Set<ActivityDefinition.ActivityType> injectableTypes = Set.of(
            ActivityDefinition.ActivityType.SERVICE_TASK,
            ActivityDefinition.ActivityType.USER_TASK,
            ActivityDefinition.ActivityType.RECEIVE_TASK
        );

        List<InjectionPolicy> policies = policyRepository
            .findByTenantIdAndProcessKeyAndActiveTrue(tenantId, processKey);

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Boolean> hasBefore = new HashMap<>();
        Map<String, Boolean> hasAfter = new HashMap<>();

        List<Map<String, Object>> policyDetails = policies.stream().map(policy -> {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("id", policy.getId());
            detail.put("activityId", policy.getActivityId());
            detail.put("injectionPoint", policy.getInjectionPoint().name());
            detail.put("serviceKey", policy.getServiceKey());
            detail.put("serviceName", policy.getServiceName());
            detail.put("failureMode", policy.getFailureMode() != null ? policy.getFailureMode().name() : "CONTINUE");
            detail.put("priority", policy.getPriority());

            boolean activityExists = activityIdSet.contains(policy.getActivityId());
            boolean serviceExists = serviceRegistryRepository
                .findByServiceKeyAndActiveTrue(policy.getServiceKey()).isPresent();

            detail.put("activityExists", activityExists);
            detail.put("serviceExists", serviceExists);

            String severity;
            if (!activityExists) {
                severity = "WARNING";
                warnings.add("Policy '" + policy.getServiceKey() + "' targets activity '"
                    + policy.getActivityId() + "' which does not exist in '" + processKey + "'. This policy will never fire.");
            } else if (!serviceExists) {
                if (policy.getFailureMode() == InjectionPolicy.FailureMode.FAIL_ACTIVITY) {
                    severity = "ERROR";
                    errors.add("Policy on activity '" + policy.getActivityId() + "' uses service '"
                        + policy.getServiceKey() + "' which is not in the service registry. "
                        + "FAIL_ACTIVITY mode will crash the workflow when this activity runs.");
                } else {
                    severity = "WARNING";
                    warnings.add("Policy on activity '" + policy.getActivityId() + "' uses service '"
                        + policy.getServiceKey() + "' which is not in the service registry. "
                        + "CONTINUE mode will skip it silently.");
                }
            } else {
                severity = "OK";
                // Track coverage for injectable activities
                if (activityDefs.stream().anyMatch(a ->
                        a.getActivityId().equals(policy.getActivityId())
                        && injectableTypes.contains(a.getActivityType()))) {
                    if (policy.getInjectionPoint() == InjectionPolicy.InjectionPoint.BEFORE) {
                        hasBefore.put(policy.getActivityId(), true);
                    } else if (policy.getInjectionPoint() == InjectionPolicy.InjectionPoint.AFTER) {
                        hasAfter.put(policy.getActivityId(), true);
                    }
                }
            }
            detail.put("severity", severity);
            return detail;
        }).collect(Collectors.toList());

        List<Map<String, Object>> activityCoverage = activityDefs.stream()
            .filter(a -> injectableTypes.contains(a.getActivityType()))
            .map(a -> {
                Map<String, Object> coverage = new LinkedHashMap<>();
                coverage.put("activityId", a.getActivityId());
                coverage.put("activityName", a.getActivityName());
                coverage.put("activityType", a.getActivityType().name());
                coverage.put("hasBefore", hasBefore.getOrDefault(a.getActivityId(), false));
                coverage.put("hasAfter", hasAfter.getOrDefault(a.getActivityId(), false));
                return coverage;
            })
            .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("tenantId", tenantId);
        response.put("processKey", processKey);
        response.put("processName", processDef.get().getName());
        response.put("valid", errors.isEmpty());
        response.put("activities", activityCoverage);
        response.put("policies", policyDetails);
        response.put("errors", errors);
        response.put("warnings", warnings);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/audit-logs")    public ResponseEntity<List<PolicyAuditLog>> getAuditLogs(
            HttpServletRequest request,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String policyId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {

        String role = role(request);
        if (!"TENANT_ADMIN".equals(role) && !"SUPER_ADMIN".equals(role)) {
            throw new ResponseStatusException(FORBIDDEN, "Only admin users can access policy audit logs");
        }

        String effectiveTenantId = tenantId;
        if (!isSuperAdmin(request)) {
            String authenticatedTenantId = requiredTenant(request);
            if (tenantId != null && !authenticatedTenantId.equals(tenantId)) {
                throw new ResponseStatusException(FORBIDDEN, "Cross-tenant policy audit access is not allowed");
            }
            effectiveTenantId = authenticatedTenantId;
        }

        Instant fromInstant = parseInstant(from, "from");
        Instant toInstant = parseInstant(to, "to");
        if (fromInstant != null && toInstant != null && fromInstant.isAfter(toInstant)) {
            throw new ResponseStatusException(BAD_REQUEST, "'from' must be before or equal to 'to'");
        }

        return ResponseEntity.ok(policyAuditService.getAuditLogs(effectiveTenantId, policyId, fromInstant, toInstant));
    }

    private void ensureCanAccessTenantPolicy(HttpServletRequest request, String policyTenantId) {
        if (isSuperAdmin(request)) {
            return;
        }
        String authenticatedTenantId = requiredTenant(request);
        if (!authenticatedTenantId.equals(policyTenantId)) {
            throw new ResponseStatusException(FORBIDDEN, "Cross-tenant policy access is not allowed");
        }
    }

    private boolean isSuperAdmin(HttpServletRequest request) {
        return "SUPER_ADMIN".equals(role(request));
    }

    private String requiredTenant(HttpServletRequest request) {
        String tenantId = (String) request.getAttribute("tenantId");
        if (tenantId == null || tenantId.isBlank()) {
            throw new ResponseStatusException(FORBIDDEN, "Tenant context is required");
        }
        return tenantId;
    }

    private String actor(HttpServletRequest request) {
        String username = (String) request.getAttribute("username");
        return username == null || username.isBlank() ? "unknown" : username;
    }

    private void requireAdminRole(HttpServletRequest request) {
        String role = role(request);
        if (!"TENANT_ADMIN".equals(role) && !"SUPER_ADMIN".equals(role)) {
            throw new ResponseStatusException(FORBIDDEN, "Admin role is required");
        }
    }

    private String role(HttpServletRequest request) {
        String role = (String) request.getAttribute("role");
        return role == null || role.isBlank() ? "UNKNOWN" : role;
    }

    private Map<String, Object> toPolicySnapshot(InjectionPolicy policy) {
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("id", policy.getId());
        snapshot.put("tenantId", policy.getTenantId());
        snapshot.put("processKey", policy.getProcessKey());
        snapshot.put("activityId", policy.getActivityId());
        snapshot.put("injectionPoint", policy.getInjectionPoint() != null ? policy.getInjectionPoint().name() : null);
        snapshot.put("serviceKey", policy.getServiceKey());
        snapshot.put("serviceName", policy.getServiceName());
        snapshot.put("policyKey", policy.getPolicyKey());
        snapshot.put("version", policy.getVersion());
        snapshot.put("priority", policy.getPriority());
        snapshot.put("active", policy.getActive());
        snapshot.put("lifecycleStatus", policy.getLifecycleStatus() != null ? policy.getLifecycleStatus().name() : null);
        snapshot.put("condition", policy.getCondition());
        snapshot.put("timeoutMs", policy.getTimeoutMs());
        snapshot.put("maxRetries", policy.getMaxRetries());
        snapshot.put("failureMode", policy.getFailureMode() != null ? policy.getFailureMode().name() : null);
        snapshot.put("approvedBy", policy.getApprovedBy());
        snapshot.put("approvedAt", policy.getApprovedAt());
        return snapshot;
    }

    private Instant parseInstant(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (Exception e) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid '" + fieldName + "' instant format. Use ISO-8601");
        }
    }
}

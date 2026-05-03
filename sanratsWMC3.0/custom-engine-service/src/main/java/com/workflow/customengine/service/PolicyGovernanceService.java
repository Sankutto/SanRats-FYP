package com.workflow.customengine.service;

import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PolicyGovernanceService {

    private final InjectionPolicyRepository policyRepository;
    private final PolicyAuditService policyAuditService;

    @Transactional
    public InjectionPolicy submitForApproval(InjectionPolicy policy, String actor, String role) {
        requireState(policy, InjectionPolicy.LifecycleStatus.DRAFT);
        policy.setLifecycleStatus(InjectionPolicy.LifecycleStatus.PENDING_APPROVAL);
        policy.setActive(false);
        InjectionPolicy updated = policyRepository.save(policy);
        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.SUBMITTED_FOR_APPROVAL,
            updated,
            actor,
            role,
            Map.of("newStatus", updated.getLifecycleStatus().name())
        );
        return updated;
    }

    @Transactional
    public InjectionPolicy approve(InjectionPolicy policy, String actor, String role) {
        requireState(policy, InjectionPolicy.LifecycleStatus.PENDING_APPROVAL);
        policy.setLifecycleStatus(InjectionPolicy.LifecycleStatus.APPROVED);
        policy.setApprovedBy(actor);
        policy.setApprovedAt(LocalDateTime.now());
        policy.setActive(false);
        InjectionPolicy updated = policyRepository.save(policy);
        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.APPROVED,
            updated,
            actor,
            role,
            Map.of("approvedBy", actor, "newStatus", updated.getLifecycleStatus().name())
        );
        return updated;
    }

    @Transactional
    public InjectionPolicy activate(InjectionPolicy policy, String actor, String role) {
        if (policy.getLifecycleStatus() != InjectionPolicy.LifecycleStatus.APPROVED
            && policy.getLifecycleStatus() != InjectionPolicy.LifecycleStatus.ACTIVE) {
            throw new IllegalArgumentException("Only APPROVED policies can be activated");
        }
        policy.setLifecycleStatus(InjectionPolicy.LifecycleStatus.ACTIVE);
        policy.setActive(true);
        InjectionPolicy updated = policyRepository.save(policy);
        if (policy.getPolicyKey() != null && !policy.getPolicyKey().isBlank()) {
            policyRepository.deactivateOtherVersions(policy.getPolicyKey(), updated.getId());
        }
        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.ACTIVATED,
            updated,
            actor,
            role,
            Map.of("newStatus", updated.getLifecycleStatus().name())
        );
        return updated;
    }

    @Transactional
    public InjectionPolicy retire(InjectionPolicy policy, String actor, String role) {
        if (policy.getLifecycleStatus() == InjectionPolicy.LifecycleStatus.RETIRED) {
            throw new IllegalArgumentException("Policy already retired");
        }
        policy.setLifecycleStatus(InjectionPolicy.LifecycleStatus.RETIRED);
        policy.setActive(false);
        InjectionPolicy updated = policyRepository.save(policy);
        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.RETIRED,
            updated,
            actor,
            role,
            Map.of("newStatus", updated.getLifecycleStatus().name())
        );
        return updated;
    }

    private void requireState(InjectionPolicy policy, InjectionPolicy.LifecycleStatus expected) {
        if (policy.getLifecycleStatus() != expected) {
            throw new IllegalArgumentException(
                "Invalid policy state transition. Expected: " + expected + ", actual: " + policy.getLifecycleStatus());
        }
    }
}

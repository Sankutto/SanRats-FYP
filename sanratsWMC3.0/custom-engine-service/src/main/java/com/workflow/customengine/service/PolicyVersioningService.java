package com.workflow.customengine.service;

import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PolicyVersioningService {

    private final InjectionPolicyRepository policyRepository;
    private final PolicyAuditService policyAuditService;

    @Transactional
    public InjectionPolicy createVersionFromUpdate(
            InjectionPolicy existing,
            InjectionPolicy request,
            String actor,
            String actorRole) {
        String policyKey = normalizePolicyKey(existing);
        int nextVersion = nextVersion(policyKey);

        InjectionPolicy next = cloneForNextVersion(existing, request, policyKey, nextVersion, actor);
        InjectionPolicy saved = policyRepository.save(next);
        policyRepository.deactivateOtherVersions(policyKey, saved.getId());

        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.VERSION_CREATED,
            saved,
            actor,
            actorRole,
            Map.of(
                "previousVersionId", existing.getId(),
                "previousVersion", existing.getVersion(),
                "newVersionId", saved.getId(),
                "newVersion", saved.getVersion()
            )
        );
        return saved;
    }

    @Transactional
    public InjectionPolicy rollback(
            InjectionPolicy current,
            int targetVersion,
            String actor,
            String actorRole) {
        String policyKey = normalizePolicyKey(current);
        InjectionPolicy target = policyRepository.findByPolicyKeyAndVersion(policyKey, targetVersion)
            .orElseThrow(() -> new IllegalArgumentException("Target policy version not found: " + targetVersion));

        int nextVersion = nextVersion(policyKey);
        InjectionPolicy rollbackVersion = cloneForNextVersion(target, target, policyKey, nextVersion, actor);
        rollbackVersion.setLifecycleStatus(InjectionPolicy.LifecycleStatus.ACTIVE);
        rollbackVersion.setActive(true);
        InjectionPolicy saved = policyRepository.save(rollbackVersion);
        policyRepository.deactivateOtherVersions(policyKey, saved.getId());

        policyAuditService.recordPolicyChange(
            PolicyAuditService.PolicyAuditAction.ROLLED_BACK,
            saved,
            actor,
            actorRole,
            Map.of(
                "rolledBackFromVersionId", current.getId(),
                "rolledBackFromVersion", current.getVersion(),
                "rollbackTargetVersionId", target.getId(),
                "rollbackTargetVersion", targetVersion,
                "newActiveVersionId", saved.getId(),
                "newActiveVersion", saved.getVersion()
            )
        );
        return saved;
    }

    @Transactional(readOnly = true)
    public List<InjectionPolicy> versions(String policyKey) {
        return policyRepository.findByPolicyKeyOrderByVersionDesc(policyKey);
    }

    private int nextVersion(String policyKey) {
        return policyRepository.findTopByPolicyKeyOrderByVersionDesc(policyKey)
            .map(policy -> policy.getVersion() == null ? 0 : policy.getVersion())
            .orElse(0) + 1;
    }

    private String normalizePolicyKey(InjectionPolicy policy) {
        if (policy.getPolicyKey() == null || policy.getPolicyKey().isBlank()) {
            String generated = UUID.randomUUID().toString();
            policy.setPolicyKey(generated);
            policyRepository.save(policy);
            return generated;
        }
        return policy.getPolicyKey();
    }

    private InjectionPolicy cloneForNextVersion(
            InjectionPolicy sourceForDefaults,
            InjectionPolicy sourceForUpdate,
            String policyKey,
            int version,
            String actor) {
        InjectionPolicy next = new InjectionPolicy();
        next.setTenantId(sourceForDefaults.getTenantId());
        next.setProcessKey(sourceForUpdate.getProcessKey());
        next.setActivityId(sourceForUpdate.getActivityId());
        next.setInjectionPoint(sourceForUpdate.getInjectionPoint());
        next.setServiceKey(sourceForUpdate.getServiceKey());
        next.setServiceName(sourceForUpdate.getServiceName());
        next.setPriority(sourceForUpdate.getPriority());
        next.setAsync(sourceForUpdate.getAsync());
        next.setActive(Boolean.TRUE.equals(sourceForUpdate.getActive()));
        next.setCondition(sourceForUpdate.getCondition());
        next.setTimeoutMs(sourceForUpdate.getTimeoutMs());
        next.setMaxRetries(sourceForUpdate.getMaxRetries());
        next.setFailureMode(sourceForUpdate.getFailureMode());
        next.setLifecycleStatus(sourceForUpdate.getLifecycleStatus());
        next.setApprovedBy(sourceForUpdate.getApprovedBy());
        next.setApprovedAt(sourceForUpdate.getApprovedAt());
        next.setPolicyKey(policyKey);
        next.setVersion(version);
        next.setCreatedAt(LocalDateTime.now());
        next.setCreatedBy(actor);
        if (next.getLifecycleStatus() != InjectionPolicy.LifecycleStatus.ACTIVE) {
            next.setActive(false);
        }
        return next;
    }
}

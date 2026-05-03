package com.workflow.customengine.repository;

import com.workflow.customengine.model.InjectionPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface InjectionPolicyRepository extends JpaRepository<InjectionPolicy, String> {
    List<InjectionPolicy> findByTenantIdAndProcessKeyAndActiveTrue(String tenantId, String processKey);
    List<InjectionPolicy> findByTenantIdAndProcessKeyAndActivityIdAndInjectionPointAndActiveTrue(
        String tenantId, String processKey, String activityId, InjectionPolicy.InjectionPoint injectionPoint);
    List<InjectionPolicy> findByPolicyKeyOrderByVersionDesc(String policyKey);
    Optional<InjectionPolicy> findByPolicyKeyAndVersion(String policyKey, Integer version);
    Optional<InjectionPolicy> findTopByPolicyKeyOrderByVersionDesc(String policyKey);

    @Modifying
    @Query("update InjectionPolicy p set p.active = false where p.policyKey = :policyKey and p.id <> :excludeId")
    void deactivateOtherVersions(String policyKey, String excludeId);
}

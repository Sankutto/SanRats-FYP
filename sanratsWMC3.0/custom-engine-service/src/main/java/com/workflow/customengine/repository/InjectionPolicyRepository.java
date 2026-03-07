package com.workflow.customengine.repository;

import com.workflow.customengine.model.InjectionPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InjectionPolicyRepository extends JpaRepository<InjectionPolicy, String> {
    List<InjectionPolicy> findByTenantIdAndProcessKeyAndActiveTrue(String tenantId, String processKey);
    List<InjectionPolicy> findByTenantIdAndProcessKeyAndActivityIdAndInjectionPointAndActiveTrue(
        String tenantId, String processKey, String activityId, InjectionPolicy.InjectionPoint injectionPoint);
}

package com.workflow.customengine.repository;

import com.workflow.customengine.model.ProcessInstance;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProcessInstanceRepository extends JpaRepository<ProcessInstance, String> {
    List<ProcessInstance> findByTenantId(String tenantId);
    List<ProcessInstance> findByTenantIdAndState(String tenantId, ProcessInstance.ProcessState state);
}

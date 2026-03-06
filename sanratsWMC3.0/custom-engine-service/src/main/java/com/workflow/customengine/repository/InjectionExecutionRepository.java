package com.workflow.customengine.repository;

import com.workflow.customengine.model.InjectionExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InjectionExecutionRepository extends JpaRepository<InjectionExecution, String> {
    List<InjectionExecution> findByProcessInstanceId(String processInstanceId);
    List<InjectionExecution> findByTenantIdAndStatus(String tenantId, InjectionExecution.ExecutionStatus status);
}

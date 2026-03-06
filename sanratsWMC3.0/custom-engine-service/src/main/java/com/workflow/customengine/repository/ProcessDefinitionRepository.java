package com.workflow.customengine.repository;

import com.workflow.customengine.model.ProcessDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProcessDefinitionRepository extends JpaRepository<ProcessDefinition, String> {
    Optional<ProcessDefinition> findByProcessKeyAndTenantIdAndActiveTrue(String processKey, String tenantId);
    List<ProcessDefinition> findByTenantIdAndActiveTrue(String tenantId);
    List<ProcessDefinition> findByActiveTrueOrderByCreatedAtDesc();
}

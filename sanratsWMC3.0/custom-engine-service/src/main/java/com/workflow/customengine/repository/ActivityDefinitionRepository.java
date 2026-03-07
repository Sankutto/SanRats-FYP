package com.workflow.customengine.repository;

import com.workflow.customengine.model.ActivityDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ActivityDefinitionRepository extends JpaRepository<ActivityDefinition, String> {
    List<ActivityDefinition> findByProcessDefinitionId(String processDefinitionId);
    List<ActivityDefinition> findByProcessDefinitionIdAndActivityType(String processDefinitionId, ActivityDefinition.ActivityType activityType);
    Optional<ActivityDefinition> findByProcessDefinitionIdAndActivityId(String processDefinitionId, String activityId);
}

package com.workflow.customengine.repository;

import com.workflow.customengine.model.UserTask;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UserTaskRepository extends JpaRepository<UserTask, String> {
    List<UserTask> findByTenantIdAndState(String tenantId, UserTask.TaskState state);
    List<UserTask> findByAssigneeAndState(String assignee, UserTask.TaskState state);
    List<UserTask> findByProcessInstanceId(String processInstanceId);
}

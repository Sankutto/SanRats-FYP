package com.workflow.engine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {
    private String taskId;
    private String id;  // Alias for taskId for frontend compatibility
    private String taskName;
    private String name;  // Alias for taskName for frontend compatibility
    private String taskDefinitionKey;
    private String processInstanceId;
    private String processDefinitionKey;
    private String assignee;
    private String tenantId;
    private LocalDateTime createTime;
    private Map<String, Object> variables;
}

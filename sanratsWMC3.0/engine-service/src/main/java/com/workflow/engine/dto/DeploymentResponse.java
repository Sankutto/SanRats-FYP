package com.workflow.engine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentResponse {
    private String deploymentId;
    private String processDefinitionId;
    private String processDefinitionKey;
    private String processDefinitionName;
    private String processName;
    private Integer version;
    private String category;
    private String tenantId;
    private LocalDateTime deploymentTime;
}

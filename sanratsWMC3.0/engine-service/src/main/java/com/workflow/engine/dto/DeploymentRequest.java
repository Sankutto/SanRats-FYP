package com.workflow.engine.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DeploymentRequest {
    
    @NotBlank(message = "Process name is required")
    private String processName;
    
    @NotBlank(message = "BPMN XML content is required")
    private String bpmnXml;
    
    private String category;
}

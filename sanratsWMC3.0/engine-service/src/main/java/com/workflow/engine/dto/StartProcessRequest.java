package com.workflow.engine.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

@Data
public class StartProcessRequest {
    
    @NotBlank(message = "Process definition key is required")
    private String processDefinitionKey;
    
    private String businessKey;
    private Map<String, Object> variables;
}

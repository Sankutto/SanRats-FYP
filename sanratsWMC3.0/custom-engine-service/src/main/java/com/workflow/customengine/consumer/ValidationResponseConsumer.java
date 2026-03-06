package com.workflow.customengine.consumer;

import com.workflow.customengine.service.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ValidationResponseConsumer {
    
    private final WorkflowEngine workflowEngine;
    
    @RabbitListener(queues = "validation_response_queue")
    public void handleValidationResponse(Map<String, Object> message) {
        log.info("Received validation response: {}", message);
        
        String processInstanceId = (String) message.get("processInstanceId");
        Boolean budgetValid = (Boolean) message.get("budgetValid");
        Boolean needsApproval = (Boolean) message.get("needsApproval");
        
        // Continue process with validation results
        Map<String, Object> variables = Map.of(
            "budgetValid", budgetValid,
            "needsApproval", needsApproval
        );
        
        workflowEngine.continueProcess(processInstanceId, variables);
    }
}

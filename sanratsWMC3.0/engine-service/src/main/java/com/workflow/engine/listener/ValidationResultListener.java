package com.workflow.engine.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RuntimeService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ValidationResultListener {

    private final RuntimeService runtimeService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "validation.results.engine")
    public void handleValidationResult(Map<String, Object> message) {
        try {
            String correlationId = (String) message.get("correlationId");
            String processInstanceId = correlationId; // correlationId is processInstanceId
            
            log.info("Received validation result for process: {}", processInstanceId);
            log.debug("Validation result: {}", message);

            // Set validation result variables in the process
            runtimeService.setVariable(processInstanceId, "validationResponse", message);
            runtimeService.setVariable(processInstanceId, "budgetValid", message.get("budgetValid"));
            runtimeService.setVariable(processInstanceId, "needsApproval", message.get("needsApproval"));
            runtimeService.setVariable(processInstanceId, "riskLevel", message.get("riskLevel"));
            runtimeService.setVariable(processInstanceId, "maxAllowed", message.get("maxAllowed"));

            // Trigger the receive task to continue the process
            runtimeService.trigger(
                runtimeService.createExecutionQuery()
                    .processInstanceId(processInstanceId)
                    .activityId("waitForValidationResult")
                    .singleResult()
                    .getId()
            );
            
            log.info("Process {} triggered to continue after validation", processInstanceId);
            
        } catch (Exception e) {
            log.error("Error processing validation result: {}", e.getMessage(), e);
        }
    }
}

package com.workflow.engine.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

import static com.workflow.engine.config.RabbitMQConfig.WORKFLOW_EVENTS_EXCHANGE;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishValidationRequest(String tenantId, String processInstanceId, 
                                        Double amount, String department, String requestType) {
        String routingKey = "validation.request." + tenantId;
        
        Map<String, Object> message = new HashMap<>();
        message.put("tenantId", tenantId);
        message.put("processInstanceId", processInstanceId);
        message.put("amount", amount);
        message.put("department", department);
        message.put("requestType", requestType);
        message.put("correlationId", processInstanceId);
        
        log.info("Publishing validation request to RabbitMQ: routingKey={}, processInstanceId={}", 
                routingKey, processInstanceId);
        
        rabbitTemplate.convertAndSend(WORKFLOW_EVENTS_EXCHANGE, routingKey, message);
    }

    public void publishNotificationRequest(String tenantId, String processInstanceId,
                                          String recipientEmail, String templateName, Map<String, Object> data) {
        String routingKey = "notification.send." + tenantId;
        
        Map<String, Object> message = new HashMap<>();
        message.put("tenantId", tenantId);
        message.put("processInstanceId", processInstanceId);
        message.put("recipientEmail", recipientEmail);
        message.put("templateName", templateName);
        message.put("data", data);
        message.put("correlationId", processInstanceId);
        
        log.info("Publishing notification request to RabbitMQ: routingKey={}, processInstanceId={}", 
                routingKey, processInstanceId);
        
        rabbitTemplate.convertAndSend(WORKFLOW_EVENTS_EXCHANGE, routingKey, message);
    }
}

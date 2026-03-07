package com.workflow.engine.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RuntimeService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationStatusListener {

    private final RuntimeService runtimeService;

    @RabbitListener(queues = "notification.status.engine")
    public void handleNotificationStatus(Map<String, Object> message) {
        try {
            String correlationId = (String) message.get("correlationId");
            String processInstanceId = correlationId;
            
            log.info("Received notification status for process: {}", processInstanceId);
            log.debug("Notification status: {}", message);

            // Set notification status in process variables
            runtimeService.setVariable(processInstanceId, "notificationSent", true);
            runtimeService.setVariable(processInstanceId, "notificationId", message.get("notificationId"));

            log.info("Notification status updated for process: {}", processInstanceId);
            
        } catch (Exception e) {
            log.error("Error processing notification status: {}", e.getMessage(), e);
        }
    }
}

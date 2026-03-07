package com.workflow.engine.delegate;

import com.workflow.engine.service.EventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component("publishNotificationDelegate")
@RequiredArgsConstructor
public class PublishNotificationDelegate implements JavaDelegate {

    private final EventPublisher eventPublisher;

    @Override
    public void execute(DelegateExecution execution) {
        String tenantId = (String) execution.getVariable("tenantId");
        String processInstanceId = execution.getProcessInstanceId();
        String recipientEmail = (String) execution.getVariable("recipientEmail");
        String templateName = (String) execution.getVariable("templateName");
        
        // Build notification data from process variables
        Map<String, Object> data = new HashMap<>();
        data.put("requestType", execution.getVariable("requestType"));
        data.put("amount", execution.getVariable("amount"));
        data.put("department", execution.getVariable("department"));
        
        // Add template-specific data
        if (execution.hasVariable("decision")) {
            data.put("decision", execution.getVariable("decision"));
        }
        if (execution.hasVariable("approverName")) {
            data.put("approverName", execution.getVariable("approverName"));
        }
        
        log.info("Publishing notification event: tenantId={}, processInstanceId={}, template={}", 
                tenantId, processInstanceId, templateName);

        eventPublisher.publishNotificationRequest(tenantId, processInstanceId, recipientEmail, templateName, data);
    }
}

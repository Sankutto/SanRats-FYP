package com.workflow.engine.delegate;

import com.workflow.engine.service.EventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

@Slf4j
@Component("publishValidationRequestDelegate")
@RequiredArgsConstructor
public class PublishValidationRequestDelegate implements JavaDelegate {

    private final EventPublisher eventPublisher;

    @Override
    public void execute(DelegateExecution execution) {
        String tenantId = (String) execution.getVariable("tenantId");
        String processInstanceId = execution.getProcessInstanceId();
        Double amount = getDoubleVariable(execution, "amount");
        String department = (String) execution.getVariable("department");
        String requestType = (String) execution.getVariable("requestType");

        log.info("Publishing validation request event: tenantId={}, processInstanceId={}, amount={}", 
                tenantId, processInstanceId, amount);

        eventPublisher.publishValidationRequest(tenantId, processInstanceId, amount, department, requestType);
    }

    private Double getDoubleVariable(DelegateExecution execution, String variableName) {
        Object value = execution.getVariable(variableName);
        if (value instanceof Integer) {
            return ((Integer) value).doubleValue();
        } else if (value instanceof Double) {
            return (Double) value;
        } else if (value instanceof String) {
            return Double.parseDouble((String) value);
        }
        return 0.0;
    }
}

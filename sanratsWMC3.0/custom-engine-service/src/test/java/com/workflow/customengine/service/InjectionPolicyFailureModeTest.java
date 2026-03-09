package com.workflow.customengine.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.model.ProcessInstance;
import com.workflow.customengine.model.ServiceRegistry;
import com.workflow.customengine.repository.InjectionExecutionRepository;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import com.workflow.customengine.repository.ServiceRegistryRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InjectionPolicyFailureModeTest {

    @Mock
    private InjectionPolicyRepository policyRepository;
    @Mock
    private ServiceRegistryRepository serviceRegistryRepository;
    @Mock
    private InjectionExecutionRepository executionRepository;
    @Mock
    private ServiceInvoker serviceInvoker;

    private InjectionPolicyService injectionPolicyService;

    @BeforeEach
    void setUp() {
        when(executionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        injectionPolicyService = new InjectionPolicyService(
            policyRepository,
            serviceRegistryRepository,
            executionRepository,
            serviceInvoker,
            new ObjectMapper(),
            new SimpleMeterRegistry()
        );
    }

    @Test
    void continueModeShouldNotFailWorkflowOnInjectionError() throws Exception {
        ProcessInstance instance = buildInstance();
        InjectionPolicy policy = buildPolicy(InjectionPolicy.FailureMode.CONTINUE);
        ServiceRegistry service = buildService();

        when(serviceRegistryRepository.findByServiceKeyAndActiveTrue("validation-service"))
            .thenReturn(Optional.of(service));
        when(serviceInvoker.invoke(any(), any(), any(), any()))
            .thenThrow(new RuntimeException("downstream unavailable"));

        assertDoesNotThrow(() -> injectionPolicyService.executeInjection(instance, policy));
    }

    @Test
    void failActivityModeShouldThrowOnInjectionError() throws Exception {
        ProcessInstance instance = buildInstance();
        InjectionPolicy policy = buildPolicy(InjectionPolicy.FailureMode.FAIL_ACTIVITY);
        ServiceRegistry service = buildService();

        when(serviceRegistryRepository.findByServiceKeyAndActiveTrue("validation-service"))
            .thenReturn(Optional.of(service));
        when(serviceInvoker.invoke(any(), any(), any(), any()))
            .thenThrow(new RuntimeException("downstream unavailable"));

        assertThrows(RuntimeException.class, () -> injectionPolicyService.executeInjection(instance, policy));
    }

    private ProcessInstance buildInstance() {
        ProcessInstance instance = new ProcessInstance();
        instance.setId("pi-1");
        instance.setTenantId("tenant_001");
        instance.setProcessKey("policyDrivenApproval");
        instance.setCurrentActivityId("preValidation");
        return instance;
    }

    private InjectionPolicy buildPolicy(InjectionPolicy.FailureMode failureMode) {
        InjectionPolicy policy = new InjectionPolicy();
        policy.setId("policy-1");
        policy.setServiceKey("validation-service");
        policy.setFailureMode(failureMode);
        policy.setTimeoutMs(1000L);
        policy.setMaxRetries(1);
        return policy;
    }

    private ServiceRegistry buildService() {
        ServiceRegistry service = new ServiceRegistry();
        service.setServiceKey("validation-service");
        service.setProtocol(ServiceRegistry.Protocol.REST);
        service.setEndpoint("http://localhost/validate");
        return service;
    }
}

package com.workflow.customengine.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.ProcessDefinition;
import com.workflow.customengine.model.ProcessInstance;
import com.workflow.customengine.repository.*;
import com.workflow.customengine.service.RatsAuthClient;
import com.workflow.customengine.service.WorkflowEngine;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = WorkflowController.class)
@AutoConfigureMockMvc(addFilters = false)
class WorkflowControllerTenantIsolationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private WorkflowEngine workflowEngine;

    @MockBean
    private ProcessInstanceRepository processInstanceRepository;

    @MockBean
    private UserTaskRepository userTaskRepository;

    @MockBean
    private ProcessDefinitionRepository processDefinitionRepository;

    @MockBean
    private ActivityDefinitionRepository activityDefinitionRepository;

    @MockBean
    private InjectionExecutionRepository injectionExecutionRepository;

    @MockBean
    private InjectionPolicyRepository injectionPolicyRepository;

    @MockBean
    private RatsAuthClient ratsAuthClient;

    @Test
    void listProcessesShouldRejectCrossTenantAccess() throws Exception {
        mockMvc.perform(get("/api/tenants/tenant_002/processes")
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "TENANT_ADMIN")
                .requestAttr("username", "user-1"))
            .andExpect(status().isForbidden());
    }

    @Test
    void listProcessesShouldAllowSuperAdminAcrossTenants() throws Exception {
        ProcessDefinition pd = new ProcessDefinition();
        pd.setId("def-1");
        pd.setTenantId("tenant_002");
        pd.setProcessKey("policyDrivenApproval");
        pd.setName("Policy Driven Approval");
        pd.setVersion(1);
        pd.setActive(true);
        pd.setCreatedAt(LocalDateTime.now());
        when(processDefinitionRepository.findAll()).thenReturn(List.of(pd));

        mockMvc.perform(get("/api/tenants/tenant_002/processes")
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "SUPER_ADMIN")
                .requestAttr("username", "admin-1"))
            .andExpect(status().isOk());
    }

    @Test
    void startProcessShouldRejectCrossTenantAccess() throws Exception {
        Map<String, Object> payload = Map.of(
            "processDefinitionKey", "policyDrivenApproval",
            "variables", Map.of("approved", true)
        );

        mockMvc.perform(post("/api/tenants/tenant_002/process/start")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload))
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "TENANT_ADMIN")
                .requestAttr("username", "user-1"))
            .andExpect(status().isForbidden());

        verify(workflowEngine, never()).startProcess(anyString(), anyString(), anyString(), anyMap(), anyString());
    }
}

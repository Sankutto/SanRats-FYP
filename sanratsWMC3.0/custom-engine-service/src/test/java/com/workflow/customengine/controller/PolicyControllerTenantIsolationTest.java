package com.workflow.customengine.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.model.PolicyAuditLog;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import com.workflow.customengine.service.InjectionPolicyService;
import com.workflow.customengine.service.PolicyAuditService;
import com.workflow.customengine.service.PolicyVersioningService;
import com.workflow.customengine.service.RatsAuthClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PolicyController.class)
@AutoConfigureMockMvc(addFilters = false)
class PolicyControllerTenantIsolationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private InjectionPolicyRepository policyRepository;

    @MockBean
    private InjectionPolicyService injectionPolicyService;

    @MockBean
    private PolicyAuditService policyAuditService;

    @MockBean
    private PolicyVersioningService policyVersioningService;

    @MockBean
    private RatsAuthClient ratsAuthClient;

    @Test
    void getPolicyShouldRejectCrossTenantAccess() throws Exception {
        InjectionPolicy policy = new InjectionPolicy();
        policy.setId("p-1");
        policy.setTenantId("tenant_002");
        when(policyRepository.findById("p-1")).thenReturn(Optional.of(policy));

        mockMvc.perform(get("/api/policies/p-1")
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "TENANT_ADMIN")
                .requestAttr("username", "user-1"))
            .andExpect(status().isForbidden());
    }

    @Test
    void createPolicyShouldRejectMismatchedTenantPayload() throws Exception {
        InjectionPolicy payload = new InjectionPolicy();
        payload.setTenantId("tenant_002");
        payload.setProcessKey("policyDrivenApproval");
        payload.setActivityId("preValidation");
        payload.setServiceKey("svc-a");
        payload.setServiceName("Service A");

        mockMvc.perform(post("/api/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload))
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "TENANT_ADMIN")
                .requestAttr("username", "user-1"))
            .andExpect(status().isForbidden());

        verify(policyRepository, never()).save(any(InjectionPolicy.class));
    }

    @Test
    void createPolicyShouldAllowSameTenantAndWriteAuditLog() throws Exception {
        InjectionPolicy payload = new InjectionPolicy();
        payload.setTenantId("tenant_001");
        payload.setProcessKey("policyDrivenApproval");
        payload.setActivityId("preValidation");
        payload.setServiceKey("svc-a");
        payload.setServiceName("Service A");

        InjectionPolicy saved = new InjectionPolicy();
        saved.setId("p-2");
        saved.setTenantId("tenant_001");
        saved.setProcessKey(payload.getProcessKey());
        saved.setActivityId(payload.getActivityId());
        saved.setServiceKey(payload.getServiceKey());
        saved.setServiceName(payload.getServiceName());

        when(policyRepository.save(any(InjectionPolicy.class))).thenReturn(saved);

        mockMvc.perform(post("/api/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload))
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "TENANT_ADMIN")
                .requestAttr("username", "user-1"))
            .andExpect(status().isOk());

        verify(policyAuditService).recordPolicyChange(
            any(PolicyAuditService.PolicyAuditAction.class),
            any(InjectionPolicy.class),
            any(String.class),
            any(String.class),
            any()
        );
    }

    @Test
    void auditLogsShouldRejectCrossTenantAccessForTenantAdmin() throws Exception {
        mockMvc.perform(get("/api/policies/audit-logs")
                .param("tenantId", "tenant_002")
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "TENANT_ADMIN")
                .requestAttr("username", "user-1"))
            .andExpect(status().isForbidden());
    }

    @Test
    void auditLogsShouldAllowSuperAdminAndReturnData() throws Exception {
        PolicyAuditLog log = new PolicyAuditLog();
        log.setId("log-1");
        log.setTenantId("tenant_002");
        log.setActor("admin-1");
        log.setOccurredAt(Instant.parse("2026-03-08T00:00:00Z"));
        when(policyAuditService.getAuditLogs("tenant_002", null, null, null)).thenReturn(List.of(log));

        mockMvc.perform(get("/api/policies/audit-logs")
                .param("tenantId", "tenant_002")
                .requestAttr("tenantId", "tenant_001")
                .requestAttr("role", "SUPER_ADMIN")
                .requestAttr("username", "admin-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("log-1"))
            .andExpect(jsonPath("$[0].tenantId").value("tenant_002"));
    }
}

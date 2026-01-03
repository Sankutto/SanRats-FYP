package com.sanrats.tabepm.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.dto.BulkValidationRequest;
import com.sanrats.tabepm.dto.BulkValidationResponse;
import com.sanrats.tabepm.security.JwtService;
import com.sanrats.tabepm.service.BindingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for bulk validation endpoint.
 */
@WebMvcTest(BindingController.class)
@ActiveProfiles("test")
class BulkValidationControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @MockBean
        private BindingService bindingService;

        @MockBean
        private JwtService jwtService;

        @Test
        @DisplayName("POST /api/v1/bindings/validate-access - should return authorized when valid")
        @WithMockUser
        void shouldReturnAuthorizedForValidRequest() throws Exception {
                // Given
                BulkValidationRequest request = BulkValidationRequest.builder()
                                .tenantId("tenant_001")
                                .customizationIds(List.of("techcorp-employee-validation"))
                                .build();

                BulkValidationResponse response = BulkValidationResponse.authorized(
                                "tenant_001",
                                List.of(BulkValidationResponse.CustomizationAccess.builder()
                                                .customizationId("techcorp-employee-validation")
                                                .customizationName("TechCorp Employee Validation")
                                                .isActive(true)
                                                .extensionPointKey("employee.validation.rules")
                                                .serviceEndpoint("http://localhost:8091/validate")
                                                .fallbackPolicy("USE_DEFAULT")
                                                .build()));

                when(bindingService.validateBulkAccess(anyString(), anyList(), anyBoolean()))
                                .thenReturn(response);

                // When/Then
                mockMvc.perform(post("/api/v1/bindings/validate-access")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.authorized").value(true))
                                .andExpect(jsonPath("$.data.tenantId").value("tenant_001"))
                                .andExpect(jsonPath("$.data.bindings").isArray())
                                .andExpect(jsonPath("$.data.bindings[0].customizationId")
                                                .value("techcorp-employee-validation"));
        }

        @Test
        @DisplayName("POST /api/v1/bindings/validate-access - should return unauthorized when missing access")
        @WithMockUser
        void shouldReturnUnauthorizedForMissingAccess() throws Exception {
                // Given
                BulkValidationRequest request = BulkValidationRequest.builder()
                                .tenantId("tenant_001")
                                .customizationIds(List.of("nonexistent-customization"))
                                .build();

                BulkValidationResponse response = BulkValidationResponse.unauthorized(
                                "tenant_001",
                                List.of(),
                                List.of("nonexistent-customization"),
                                1);

                when(bindingService.validateBulkAccess(anyString(), anyList(), anyBoolean()))
                                .thenReturn(response);

                // When/Then
                mockMvc.perform(post("/api/v1/bindings/validate-access")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isOk()) // Returns 200, not 403
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.authorized").value(false))
                                .andExpect(jsonPath("$.data.missingAccess[0]").value("nonexistent-customization"));
        }

        @Test
        @DisplayName("POST /api/v1/bindings/validate-access - should validate request body")
        @WithMockUser
        void shouldValidateRequestBody() throws Exception {
                // Given - missing tenantId
                String invalidRequest = "{\"customizationIds\": [\"test\"]}";

                // When/Then
                mockMvc.perform(post("/api/v1/bindings/validate-access")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("POST /api/v1/bindings/validate-access - should validate empty customization list")
        @WithMockUser
        void shouldValidateEmptyCustomizationList() throws Exception {
                // Given - empty customizationIds
                String invalidRequest = "{\"tenantId\": \"tenant_001\", \"customizationIds\": []}";

                // When/Then
                mockMvc.perform(post("/api/v1/bindings/validate-access")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("POST /api/v1/bindings/validate-access - should respect activeOnly parameter")
        @WithMockUser
        void shouldRespectActiveOnlyParameter() throws Exception {
                // Given
                BulkValidationRequest request = BulkValidationRequest.builder()
                                .tenantId("tenant_001")
                                .customizationIds(List.of("techcorp-employee-validation"))
                                .build();

                BulkValidationResponse responseForInactive = BulkValidationResponse.authorized(
                                "tenant_001",
                                List.of(BulkValidationResponse.CustomizationAccess.builder()
                                                .customizationId("techcorp-employee-validation")
                                                .customizationName("TechCorp Employee Validation")
                                                .isActive(false) // Inactive binding
                                                .extensionPointKey("employee.validation.rules")
                                                .serviceEndpoint(
                                                                "http://localhost:8091/api/customizations/employee/validation/execute")
                                                .fallbackPolicy("USE_DEFAULT")
                                                .build()));

                // Mock for activeOnly=false parameter - should return the inactive binding
                when(bindingService.validateBulkAccess(eq("tenant_001"), anyList(), eq(false)))
                                .thenReturn(responseForInactive);

                // When/Then - activeOnly=false should include inactive bindings
                mockMvc.perform(post("/api/v1/bindings/validate-access")
                                .with(csrf())
                                .param("activeOnly", "false")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.authorized").value(true))
                                .andExpect(jsonPath("$.data.bindings").isArray())
                                .andExpect(jsonPath("$.data.bindings[0].active").value(false));
        }
}

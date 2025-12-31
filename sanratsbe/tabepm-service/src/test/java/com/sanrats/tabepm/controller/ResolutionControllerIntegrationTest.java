package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ResolutionDTO;
import com.sanrats.tabepm.service.ResolutionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.sanrats.tabepm.security.JwtService;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for ResolutionController.
 */
@WebMvcTest(ResolutionController.class)
@ActiveProfiles("test")
class ResolutionControllerIntegrationTest {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private ResolutionService resolutionService;

        @MockBean
        private JwtService jwtService;

        @Test
        @DisplayName("GET /api/v1/resolve should return CUSTOM resolution when binding exists")
        @WithMockUser
        void resolve_WhenBindingExists_ShouldReturnCustomResolution() throws Exception {
                // Given
                ResolutionDTO customResolution = ResolutionDTO.builder()
                                .type("CUSTOM")
                                .customizationId("tech-employee-validation")
                                .customizationEndpoint("http://localhost:8090/api/v1/employee/validate")
                                .timeoutMs(3000)
                                .retryCount(1)
                                .fallbackPolicy("USE_DEFAULT")
                                .healthy(true)
                                .build();

                when(resolutionService.resolve("tenant_001", "employee.validation.rules"))
                                .thenReturn(customResolution);

                // When/Then
                mockMvc.perform(get("/api/v1/resolve")
                                .param("tenantId", "tenant_001")
                                .param("extensionPointKey", "employee.validation.rules")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.type").value("CUSTOM"))
                                .andExpect(jsonPath("$.customizationId").value("tech-employee-validation"))
                                .andExpect(jsonPath("$.customizationEndpoint")
                                                .value("http://localhost:8090/api/v1/employee/validate"))
                                .andExpect(jsonPath("$.timeoutMs").value(3000))
                                .andExpect(jsonPath("$.fallbackPolicy").value("USE_DEFAULT"))
                                .andExpect(jsonPath("$.healthy").value(true));
        }

        @Test
        @DisplayName("GET /api/v1/resolve should return DEFAULT resolution when no binding exists")
        @WithMockUser
        void resolve_WhenNoBindingExists_ShouldReturnDefaultResolution() throws Exception {
                // Given
                ResolutionDTO defaultResolution = ResolutionDTO.defaultResolution();

                when(resolutionService.resolve("tenant_002", "employee.validation.rules"))
                                .thenReturn(defaultResolution);

                // When/Then
                mockMvc.perform(get("/api/v1/resolve")
                                .param("tenantId", "tenant_002")
                                .param("extensionPointKey", "employee.validation.rules")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.type").value("DEFAULT"))
                                .andExpect(jsonPath("$.customizationId").doesNotExist());
        }

        @Test
        @DisplayName("GET /api/v1/resolve should return 400 when tenantId is missing")
        @WithMockUser
        void resolve_WhenTenantIdMissing_ShouldReturn400() throws Exception {
                mockMvc.perform(get("/api/v1/resolve")
                                .param("extensionPointKey", "employee.validation.rules")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GET /api/v1/resolve should return 400 when extensionPointKey is missing")
        @WithMockUser
        void resolve_WhenExtensionPointKeyMissing_ShouldReturn400() throws Exception {
                mockMvc.perform(get("/api/v1/resolve")
                                .param("tenantId", "tenant_001")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GET /api/v1/resolve/exists should return true when binding exists")
        @WithMockUser
        void hasBinding_WhenExists_ShouldReturnTrue() throws Exception {
                // Given
                when(resolutionService.hasBinding("tenant_001", "employee.validation.rules"))
                                .thenReturn(true);

                // When/Then
                mockMvc.perform(get("/api/v1/resolve/exists")
                                .param("tenantId", "tenant_001")
                                .param("extensionPointKey", "employee.validation.rules")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data").value(true));
        }

        @Test
        @DisplayName("GET /api/v1/resolve/fast should skip health check")
        @WithMockUser
        void resolveFast_ShouldSkipHealthCheck() throws Exception {
                // Given
                ResolutionDTO resolution = ResolutionDTO.builder()
                                .type("CUSTOM")
                                .customizationId("test-customization")
                                .customizationEndpoint("http://localhost:8090/test")
                                .healthy(true)
                                .build();

                when(resolutionService.resolveWithoutHealthCheck("tenant_001", "test.extension"))
                                .thenReturn(resolution);

                // When/Then
                mockMvc.perform(get("/api/v1/resolve/fast")
                                .param("tenantId", "tenant_001")
                                .param("extensionPointKey", "test.extension")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.type").value("CUSTOM"));
        }
}

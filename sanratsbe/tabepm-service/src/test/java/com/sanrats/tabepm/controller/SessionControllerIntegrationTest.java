package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.SessionCustomizationDTO;
import com.sanrats.tabepm.dto.SessionCustomizationDTO.CustomizationKeyResponse;
import com.sanrats.tabepm.service.SessionCustomizationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import com.sanrats.tabepm.security.JwtService;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for SessionController.
 */
@WebMvcTest(SessionController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class SessionControllerIntegrationTest {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private SessionCustomizationService sessionService;

        @MockBean
        private JwtService jwtService;

        @Test
        @DisplayName("GET /session/customization-key/{tenantId} - Should return customization key")
        void getCustomizationKey_ValidTenant_ReturnsKey() throws Exception {
                // Arrange
                CustomizationKeyResponse response = CustomizationKeyResponse.builder()
                                .tenantId("tenant_001")
                                .tenantName("TechCorp")
                                .customizationKey("techcorp-v2")
                                .build();

                when(sessionService.getCustomizationKeyForTenant("tenant_001")).thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/api/v1/session/customization-key/tenant_001")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.tenantId").value("tenant_001"))
                                .andExpect(jsonPath("$.data.tenantName").value("TechCorp"))
                                .andExpect(jsonPath("$.data.customizationKey").value("techcorp-v2"));
        }

        @Test
        @DisplayName("GET /session/customizations/{customizationKey} - Should return all bindings")
        void getSessionCustomizations_ValidKey_ReturnsBindings() throws Exception {
                // Arrange
                SessionCustomizationDTO.BindingInfo binding = SessionCustomizationDTO.BindingInfo.builder()
                                .extensionPointKey("employee.validation.rules")
                                .executionMode("BEFORE")
                                .customizationId("tech-validation")
                                .customizationName("TechCorp Validation")
                                .customizationEndpoint("http://localhost:8090/api/v1/customize")
                                .timeoutMs(5000)
                                .retryCount(3)
                                .fallbackPolicy("USE_DEFAULT")
                                .priority(1)
                                .healthy(true)
                                .build();

                SessionCustomizationDTO response = SessionCustomizationDTO.builder()
                                .tenantId("tenant_001")
                                .tenantName("TechCorp")
                                .customizationKey("techcorp-v2")
                                .bindings(List.of(binding))
                                .cachedAt(LocalDateTime.now())
                                .expiresAt(LocalDateTime.now().plusHours(24))
                                .bindingCount(1)
                                .build();

                when(sessionService.getSessionCustomizations("techcorp-v2")).thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/api/v1/session/customizations/techcorp-v2")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.tenantId").value("tenant_001"))
                                .andExpect(jsonPath("$.data.customizationKey").value("techcorp-v2"))
                                .andExpect(jsonPath("$.data.bindingCount").value(1))
                                .andExpect(jsonPath("$.data.bindings[0].extensionPointKey")
                                                .value("employee.validation.rules"))
                                .andExpect(jsonPath("$.data.bindings[0].executionMode").value("BEFORE"))
                                .andExpect(jsonPath("$.data.bindings[0].customizationId").value("tech-validation"))
                                .andExpect(jsonPath("$.data.bindings[0].fallbackPolicy").value("USE_DEFAULT"));
        }

        @Test
        @DisplayName("GET /session/validate/{customizationKey} - Should return valid=true for active key")
        void validateCustomizationKey_ValidKey_ReturnsTrue() throws Exception {
                // Arrange
                when(sessionService.isValidCustomizationKey("techcorp-v2")).thenReturn(true);
                when(sessionService.getTenantIdFromCustomizationKey("techcorp-v2")).thenReturn("tenant_001");

                // Act & Assert
                mockMvc.perform(get("/api/v1/session/validate/techcorp-v2")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.customizationKey").value("techcorp-v2"))
                                .andExpect(jsonPath("$.data.valid").value(true))
                                .andExpect(jsonPath("$.data.tenantId").value("tenant_001"));
        }

        @Test
        @DisplayName("GET /session/validate/{customizationKey} - Should return valid=false for invalid key")
        void validateCustomizationKey_InvalidKey_ReturnsFalse() throws Exception {
                // Arrange
                when(sessionService.isValidCustomizationKey("invalid-key")).thenReturn(false);

                // Act & Assert
                mockMvc.perform(get("/api/v1/session/validate/invalid-key")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.customizationKey").value("invalid-key"))
                                .andExpect(jsonPath("$.data.valid").value(false));
        }

        @Test
        @DisplayName("GET /session/tenant/{customizationKey} - Should return tenant ID")
        void getTenantFromKey_ValidKey_ReturnsTenantId() throws Exception {
                // Arrange
                when(sessionService.getTenantIdFromCustomizationKey("techcorp-v2")).thenReturn("tenant_001");

                // Act & Assert
                mockMvc.perform(get("/api/v1/session/tenant/techcorp-v2")
                                .contentType(MediaType.APPLICATION_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.customizationKey").value("techcorp-v2"))
                                .andExpect(jsonPath("$.data.tenantId").value("tenant_001"));
        }
}
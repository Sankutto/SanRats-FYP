package com.sanrats.tabepm.controller.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.dto.config.*;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.service.config.ConfigurationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.*;

import com.sanrats.tabepm.security.JwtService;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ConfigurationController.class)
@DisplayName("ConfigurationController Tests")
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class ConfigurationControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @MockBean
        private ConfigurationService configurationService;

        @MockBean
        private JwtService jwtService;

        private ConfigurationDefaultDTO leaveMaxDaysDefault;
        private MergedConfigurationDTO mergedConfig;

        @BeforeEach
        void setUp() {
                leaveMaxDaysDefault = ConfigurationDefaultDTO.builder()
                                .id(UUID.randomUUID())
                                .configKey("leave.max_annual_days")
                                .configValue("20")
                                .dataType("INTEGER")
                                .category("leave")
                                .description("Maximum annual leave days")
                                .isEditable(true)
                                .build();

                Map<String, MergedConfigurationDTO.ConfigValue> configs = new LinkedHashMap<>();
                configs.put("leave.max_annual_days", MergedConfigurationDTO.ConfigValue.builder()
                                .value("999")
                                .dataType("INTEGER")
                                .category("leave")
                                .source(MergedConfigurationDTO.ConfigValue.ConfigSource.TENANT_OVERRIDE)
                                .build());

                mergedConfig = MergedConfigurationDTO.builder()
                                .tenantId("tenant_001")
                                .tenantName("TechCorp")
                                .configurations(configs)
                                .totalConfigurations(1)
                                .overriddenConfigurations(1)
                                .generatedAt(LocalDateTime.now())
                                .build();
        }

        @Nested
        @DisplayName("Default Configuration Endpoints")
        class DefaultConfigurationEndpoints {

                @Test
                @DisplayName("GET /api/v1/config/defaults - should return all defaults")
                void shouldGetAllDefaults() throws Exception {
                        when(configurationService.getAllDefaults())
                                        .thenReturn(Collections.singletonList(leaveMaxDaysDefault));

                        mockMvc.perform(get("/api/v1/config/defaults"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.success").value(true))
                                        .andExpect(jsonPath("$.data[0].configKey").value("leave.max_annual_days"))
                                        .andExpect(jsonPath("$.data[0].configValue").value("20"));
                }

                @Test
                @DisplayName("GET /api/v1/config/defaults/{key} - should return specific default")
                void shouldGetDefaultByKey() throws Exception {
                        when(configurationService.getDefault("leave.max_annual_days"))
                                        .thenReturn(leaveMaxDaysDefault);

                        mockMvc.perform(get("/api/v1/config/defaults/leave.max_annual_days"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.success").value(true))
                                        .andExpect(jsonPath("$.data.configKey").value("leave.max_annual_days"));
                }

                @Test
                @DisplayName("GET /api/v1/config/defaults/{key} - should return 404 for non-existent key")
                void shouldReturn404ForNonExistentKey() throws Exception {
                        when(configurationService.getDefault("non.existent"))
                                        .thenThrow(new ResourceNotFoundException(
                                                        "Configuration not found: non.existent"));

                        mockMvc.perform(get("/api/v1/config/defaults/non.existent"))
                                        .andExpect(status().isNotFound());
                }

                @Test
                @DisplayName("GET /api/v1/config/categories - should return all categories")
                void shouldGetAllCategories() throws Exception {
                        when(configurationService.getAllCategories())
                                        .thenReturn(Arrays.asList("employee", "leave", "system"));

                        mockMvc.perform(get("/api/v1/config/categories"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data").isArray())
                                        .andExpect(jsonPath("$.data[0]").value("employee"))
                                        .andExpect(jsonPath("$.data[1]").value("leave"))
                                        .andExpect(jsonPath("$.data[2]").value("system"));
                }

                @Test
                @DisplayName("GET /api/v1/config/category/{category} - should return configs by category")
                void shouldGetConfigsByCategory() throws Exception {
                        when(configurationService.getDefaultsByCategory("leave"))
                                        .thenReturn(Collections.singletonList(leaveMaxDaysDefault));

                        mockMvc.perform(get("/api/v1/config/category/leave"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data[0].category").value("leave"));
                }
        }

        @Nested
        @DisplayName("Tenant Configuration Endpoints")
        class TenantConfigurationEndpoints {

                @Test
                @DisplayName("GET /api/v1/config/tenant/{tenantId} - should return merged config")
                void shouldGetMergedConfiguration() throws Exception {
                        when(configurationService.getMergedConfiguration("tenant_001"))
                                        .thenReturn(mergedConfig);

                        mockMvc.perform(get("/api/v1/config/tenant/tenant_001"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.tenantId").value("tenant_001"))
                                        .andExpect(jsonPath("$.data.tenantName").value("TechCorp"))
                                        .andExpect(jsonPath("$.data.overriddenConfigurations").value(1));
                }

                @Test
                @DisplayName("GET /api/v1/config/tenant/{tenantId}/simple - should return simple config")
                void shouldGetSimplifiedConfiguration() throws Exception {
                        Map<String, String> simpleConfig = new HashMap<>();
                        simpleConfig.put("leave.max_annual_days", "999");

                        when(configurationService.getSimplifiedConfiguration("tenant_001"))
                                        .thenReturn(simpleConfig);

                        mockMvc.perform(get("/api/v1/config/tenant/tenant_001/simple"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data['leave.max_annual_days']").value("999"));
                }

                @Test
                @DisplayName("GET /api/v1/config/tenant/{tenantId}/{key} - should return specific config")
                void shouldGetTenantConfigValue() throws Exception {
                        when(configurationService.getConfigValue("tenant_001", "leave.max_annual_days"))
                                        .thenReturn("999");

                        mockMvc.perform(get("/api/v1/config/tenant/tenant_001/leave.max_annual_days"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.tenantId").value("tenant_001"))
                                        .andExpect(jsonPath("$.data.configKey").value("leave.max_annual_days"))
                                        .andExpect(jsonPath("$.data.configValue").value("999"));
                }

                @Test
                @DisplayName("PUT /api/v1/config/tenant/{tenantId}/{key} - should set config")
                void shouldSetTenantConfig() throws Exception {
                        TenantConfigurationDTO.UpdateResponse response = TenantConfigurationDTO.UpdateResponse.builder()
                                        .tenantId("tenant_001")
                                        .configKey("leave.max_annual_days")
                                        .configValue("30")
                                        .previousValue("20")
                                        .source("TENANT_OVERRIDE")
                                        .updatedAt(LocalDateTime.now())
                                        .build();

                        when(configurationService.setTenantConfig(eq("tenant_001"), eq("leave.max_annual_days"),
                                        eq("30"), anyString()))
                                        .thenReturn(response);

                        TenantConfigurationDTO.UpdateRequest request = new TenantConfigurationDTO.UpdateRequest("30");

                        mockMvc.perform(put("/api/v1/config/tenant/tenant_001/leave.max_annual_days")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(request)))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.configValue").value("30"))
                                        .andExpect(jsonPath("$.data.previousValue").value("20"))
                                        .andExpect(jsonPath("$.data.source").value("TENANT_OVERRIDE"));
                }

                @Test
                @DisplayName("PUT /api/v1/config/tenant/{tenantId}/{key} - should reject invalid value")
                void shouldRejectInvalidValue() throws Exception {
                        when(configurationService.setTenantConfig(eq("tenant_001"), eq("leave.max_annual_days"),
                                        eq("invalid"), anyString()))
                                        .thenThrow(new ValidationException(
                                                        "Invalid value 'invalid' for configuration"));

                        TenantConfigurationDTO.UpdateRequest request = new TenantConfigurationDTO.UpdateRequest(
                                        "invalid");

                        mockMvc.perform(put("/api/v1/config/tenant/tenant_001/leave.max_annual_days")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(request)))
                                        .andExpect(status().isBadRequest());
                }

                @Test
                @DisplayName("DELETE /api/v1/config/tenant/{tenantId}/{key} - should remove config")
                void shouldRemoveTenantConfig() throws Exception {
                        doNothing().when(configurationService).removeTenantConfig(eq("tenant_001"),
                                        eq("leave.max_annual_days"), anyString());

                        mockMvc.perform(delete("/api/v1/config/tenant/tenant_001/leave.max_annual_days"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.status").value("Reverted to default"));
                }

                @Test
                @DisplayName("DELETE /api/v1/config/tenant/{tenantId}/reset - should reset all configs")
                void shouldResetAllConfigs() throws Exception {
                        when(configurationService.resetTenantConfigurations(eq("tenant_001"), anyString()))
                                        .thenReturn(5);

                        mockMvc.perform(delete("/api/v1/config/tenant/tenant_001/reset"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.removedOverrides").value(5))
                                        .andExpect(jsonPath("$.data.status")
                                                        .value("All configurations reset to defaults"));
                }
        }

        @Nested
        @DisplayName("Typed Value Endpoints")
        class TypedValueEndpoints {

                @Test
                @DisplayName("GET /api/v1/config/tenant/{tenantId}/{key}/int - should return int value")
                void shouldGetIntConfig() throws Exception {
                        when(configurationService.getIntConfig("tenant_001", "leave.max_annual_days", 0))
                                        .thenReturn(999);

                        mockMvc.perform(get("/api/v1/config/tenant/tenant_001/leave.max_annual_days/int"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.value").value(999))
                                        .andExpect(jsonPath("$.data.type").value("INTEGER"));
                }

                @Test
                @DisplayName("GET /api/v1/config/tenant/{tenantId}/{key}/bool - should return bool value")
                void shouldGetBoolConfig() throws Exception {
                        when(configurationService.getBoolConfig("tenant_001", "feature.enabled", false))
                                        .thenReturn(true);

                        mockMvc.perform(get("/api/v1/config/tenant/tenant_001/feature.enabled/bool"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.value").value(true))
                                        .andExpect(jsonPath("$.data.type").value("BOOLEAN"));
                }

                @Test
                @DisplayName("GET /api/v1/config/tenant/{tenantId}/{key}/decimal - should return decimal value")
                void shouldGetDecimalConfig() throws Exception {
                        when(configurationService.getDecimalConfig("tenant_001", "rate.value", 0.0))
                                        .thenReturn(1.5);

                        mockMvc.perform(get("/api/v1/config/tenant/tenant_001/rate.value/decimal"))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.data.value").value(1.5))
                                        .andExpect(jsonPath("$.data.type").value("DECIMAL"));
                }
        }
}
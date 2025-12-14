package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.SessionCustomizationDTO;
import com.sanrats.tabepm.dto.SessionCustomizationDTO.CustomizationKeyResponse;
import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.entity.ExtensionPoint;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import com.sanrats.tabepm.repository.ExtensionPointRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import com.sanrats.tabepm.service.config.ConfigurationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for SessionCustomizationService.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SessionCustomizationServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private ExtensionBindingRepository bindingRepository;

    @Mock
    private ExtensionPointRepository extensionPointRepository;

    @Mock
    private ConfigurationService configurationService;

    @InjectMocks
    private SessionCustomizationService sessionService;

    private Tenant activeTenant;
    private Tenant inactiveTenant;
    private Customization customization;
    private ExtensionPoint extensionPoint;
    private ExtensionBinding binding;

    @BeforeEach
    void setUp() {
        // Create active tenant
        activeTenant = Tenant.builder()
                .tenantId("tenant_001")
                .tenantName("TechCorp")
                .customizationKey("techcorp-v2")
                .status("ACTIVE")
                .schemaName("tenant_001")
                .build();

        // Create inactive tenant
        inactiveTenant = Tenant.builder()
                .tenantId("tenant_002")
                .tenantName("Inactive Corp")
                .customizationKey("inactive-v1")
                .status("INACTIVE")
                .schemaName("tenant_002")
                .build();

        // Create customization
        customization = Customization.builder()
                .customizationId("tech-validation")
                .name("TechCorp Validation")
                .serviceEndpoint("http://localhost:8090/api/v1/customize")
                .timeoutMs(5000)
                .retryCount(3)
                .status("ACTIVE")
                .build();

        // Create extension point
        extensionPoint = ExtensionPoint.builder()
                .id(1)
                .extensionPointKey("employee.validation.rules")
                .serviceName("employee-service")
                .executionMode("BEFORE")
                .build();

        // Create binding
        binding = ExtensionBinding.builder()
                .id(1)
                .tenant(activeTenant)
                .extensionPointKey("employee.validation.rules")
                .customization(customization)
                .fallbackPolicy("USE_DEFAULT")
                .priority(1)
                .isActive(true)
                .build();

        // Mock for tests that use getSessionCustomizations
        when(configurationService.getSimplifiedConfiguration(anyString())).thenReturn(new HashMap<>());
    }

    @Test
    @DisplayName("getCustomizationKeyForTenant - Should return key for active tenant")
    void getCustomizationKeyForTenant_ActiveTenant_ReturnsKey() {
        // Arrange
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));

        // Act
        CustomizationKeyResponse response = sessionService.getCustomizationKeyForTenant("tenant_001");

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getTenantId()).isEqualTo("tenant_001");
        assertThat(response.getTenantName()).isEqualTo("TechCorp");
        assertThat(response.getCustomizationKey()).isEqualTo("techcorp-v2");

        verify(tenantRepository).findById("tenant_001");
    }

    @Test
    @DisplayName("getCustomizationKeyForTenant - Should throw for non-existent tenant")
    void getCustomizationKeyForTenant_NonExistentTenant_ThrowsException() {
        // Arrange
        when(tenantRepository.findById("unknown")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> sessionService.getCustomizationKeyForTenant("unknown"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Tenant not found");

        verify(tenantRepository).findById("unknown");
    }

    @Test
    @DisplayName("getCustomizationKeyForTenant - Should throw for inactive tenant")
    void getCustomizationKeyForTenant_InactiveTenant_ThrowsException() {
        // Arrange
        when(tenantRepository.findById("tenant_002")).thenReturn(Optional.of(inactiveTenant));

        // Act & Assert
        assertThatThrownBy(() -> sessionService.getCustomizationKeyForTenant("tenant_002"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not active");

        verify(tenantRepository).findById("tenant_002");
    }

    @Test
    @DisplayName("getSessionCustomizations - Should return all bindings for valid key")
    void getSessionCustomizations_ValidKey_ReturnsAllBindings() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("techcorp-v2")).thenReturn(Optional.of(activeTenant));
        when(bindingRepository.findActiveByTenantId("tenant_001")).thenReturn(List.of(binding));
        when(extensionPointRepository.findAll()).thenReturn(List.of(extensionPoint));

        // Act
        SessionCustomizationDTO response = sessionService.getSessionCustomizations("techcorp-v2");

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getTenantId()).isEqualTo("tenant_001");
        assertThat(response.getCustomizationKey()).isEqualTo("techcorp-v2");
        assertThat(response.getBindingCount()).isEqualTo(1);
        assertThat(response.getBindings()).hasSize(1);

        var bindingInfo = response.getBindings().get(0);
        assertThat(bindingInfo.getExtensionPointKey()).isEqualTo("employee.validation.rules");
        assertThat(bindingInfo.getCustomizationId()).isEqualTo("tech-validation");
        assertThat(bindingInfo.getExecutionMode()).isEqualTo("BEFORE");
        assertThat(bindingInfo.getFallbackPolicy()).isEqualTo("USE_DEFAULT");

        verify(tenantRepository).findByCustomizationKey("techcorp-v2");
        verify(bindingRepository).findActiveByTenantId("tenant_001");
    }

    @Test
    @DisplayName("getSessionCustomizations - Should return empty bindings for tenant with no bindings")
    void getSessionCustomizations_NoBindings_ReturnsEmptyList() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("techcorp-v2")).thenReturn(Optional.of(activeTenant));
        when(bindingRepository.findActiveByTenantId("tenant_001")).thenReturn(List.of());
        when(extensionPointRepository.findAll()).thenReturn(List.of(extensionPoint));

        // Act
        SessionCustomizationDTO response = sessionService.getSessionCustomizations("techcorp-v2");

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getBindingCount()).isEqualTo(0);
        assertThat(response.getBindings()).isEmpty();
    }

    @Test
    @DisplayName("getSessionCustomizations - Should throw for invalid key")
    void getSessionCustomizations_InvalidKey_ThrowsException() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("invalid-key")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> sessionService.getSessionCustomizations("invalid-key"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Invalid customization key");
    }

    @Test
    @DisplayName("isValidCustomizationKey - Should return true for valid active key")
    void isValidCustomizationKey_ValidActiveKey_ReturnsTrue() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("techcorp-v2")).thenReturn(Optional.of(activeTenant));

        // Act
        boolean result = sessionService.isValidCustomizationKey("techcorp-v2");

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("isValidCustomizationKey - Should return false for inactive tenant key")
    void isValidCustomizationKey_InactiveKey_ReturnsFalse() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("inactive-v1")).thenReturn(Optional.of(inactiveTenant));

        // Act
        boolean result = sessionService.isValidCustomizationKey("inactive-v1");

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("isValidCustomizationKey - Should return false for non-existent key")
    void isValidCustomizationKey_NonExistentKey_ReturnsFalse() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("unknown")).thenReturn(Optional.empty());

        // Act
        boolean result = sessionService.isValidCustomizationKey("unknown");

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("getTenantIdFromCustomizationKey - Should return tenant ID for valid key")
    void getTenantIdFromCustomizationKey_ValidKey_ReturnsTenantId() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("techcorp-v2")).thenReturn(Optional.of(activeTenant));

        // Act
        String tenantId = sessionService.getTenantIdFromCustomizationKey("techcorp-v2");

        // Assert
        assertThat(tenantId).isEqualTo("tenant_001");
    }

    @Test
    @DisplayName("getTenantIdFromCustomizationKey - Should throw for invalid key")
    void getTenantIdFromCustomizationKey_InvalidKey_ThrowsException() {
        // Arrange
        when(tenantRepository.findByCustomizationKey("unknown")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> sessionService.getTenantIdFromCustomizationKey("unknown"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Invalid customization key");
    }
}
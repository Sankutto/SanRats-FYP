package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.BindingDTO;
import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.entity.ExtensionPoint;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.CustomizationRepository;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import com.sanrats.tabepm.repository.ExtensionPointRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ValidationService.
 * Tests all binding validation rules.
 */
@ExtendWith(MockitoExtension.class)
class ValidationServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private ExtensionPointRepository extensionPointRepository;

    @Mock
    private CustomizationRepository customizationRepository;

    @Mock
    private ExtensionBindingRepository bindingRepository;

    @InjectMocks
    private ValidationService validationService;

    private Tenant activeTenant;
    private ExtensionPoint activeExtensionPoint;
    private Customization activeCustomization;
    private BindingDTO.CreateRequest validRequest;

    @BeforeEach
    void setUp() {
        // Setup active tenant
        activeTenant = Tenant.builder()
                .tenantId("tenant_001")
                .tenantName("Test Tenant")
                .status("ACTIVE")
                .build();

        // Setup active extension point
        activeExtensionPoint = ExtensionPoint.builder()
                .id(1)
                .extensionPointKey("employee.validation.rules")
                .serviceName("employee-service")
                .isActive(true)
                .build();

        // Setup active customization that supports the extension point
        activeCustomization = Customization.builder()
                .customizationId("test-customization")
                .name("Test Customization")
                .status("ACTIVE")
                .supportedExtensionPoints(Arrays.asList("employee.validation.rules", "employee.onboarding"))
                .build();

        // Setup valid request
        validRequest = BindingDTO.CreateRequest.builder()
                .tenantId("tenant_001")
                .extensionPointKey("employee.validation.rules")
                .customizationId("test-customization")
                .fallbackPolicy("USE_DEFAULT")
                .build();
    }

    @Test
    @DisplayName("Valid binding request should pass validation")
    void validateBindingCreation_WithValidRequest_ShouldPass() {
        // Given
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(false);

        // When/Then
        assertThatCode(() -> validationService.validateBindingCreation(validRequest))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should reject binding for non-existent tenant")
    void validateBindingCreation_WithNonExistentTenant_ShouldFail() {
        // Given
        validRequest.setTenantId("unknown_tenant");
        when(tenantRepository.findById("unknown_tenant")).thenReturn(Optional.empty());
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Tenant not found");
    }

    @Test
    @DisplayName("Should reject binding for inactive tenant")
    void validateBindingCreation_WithInactiveTenant_ShouldFail() {
        // Given
        activeTenant.setStatus("INACTIVE");
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(false);

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("Should reject binding for non-existent extension point")
    void validateBindingCreation_WithNonExistentExtensionPoint_ShouldFail() {
        // Given
        validRequest.setExtensionPointKey("unknown.extension.point");
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("unknown.extension.point"))
                .thenReturn(Optional.empty());
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Extension point not found");
    }

    @Test
    @DisplayName("Should reject binding for inactive extension point")
    void validateBindingCreation_WithInactiveExtensionPoint_ShouldFail() {
        // Given
        activeExtensionPoint.setIsActive(false);
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(false);

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("Should reject binding for non-existent customization")
    void validateBindingCreation_WithNonExistentCustomization_ShouldFail() {
        // Given
        validRequest.setCustomizationId("unknown-customization");
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("unknown-customization"))
                .thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Customization not found");
    }

    @Test
    @DisplayName("Should reject binding for inactive customization")
    void validateBindingCreation_WithInactiveCustomization_ShouldFail() {
        // Given
        activeCustomization.setStatus("DISABLED");
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(false);

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("Should reject binding when customization doesn't support extension point")
    void validateBindingCreation_CustomizationDoesNotSupportExtensionPoint_ShouldFail() {
        // Given
        activeCustomization.setSupportedExtensionPoints(Arrays.asList("other.extension.point"));
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(false);

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("does not support extension point");
    }

    @Test
    @DisplayName("Should reject duplicate binding - one binding per tenant per extension point")
    void validateBindingCreation_WithDuplicateBinding_ShouldFail() {
        // Given
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(true);  // Binding already exists!

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Binding already exists");
    }

    @Test
    @DisplayName("Should reject invalid fallback policy")
    void validateBindingCreation_WithInvalidFallbackPolicy_ShouldFail() {
        // Given
        validRequest.setFallbackPolicy("INVALID_POLICY");
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(activeTenant));
        when(extensionPointRepository.findByExtensionPointKey("employee.validation.rules"))
                .thenReturn(Optional.of(activeExtensionPoint));
        when(customizationRepository.findById("test-customization"))
                .thenReturn(Optional.of(activeCustomization));
        when(bindingRepository.existsByTenantTenantIdAndExtensionPointKey("tenant_001", "employee.validation.rules"))
                .thenReturn(false);

        // When/Then
        assertThatThrownBy(() -> validationService.validateBindingCreation(validRequest))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Invalid fallback policy");
    }
}

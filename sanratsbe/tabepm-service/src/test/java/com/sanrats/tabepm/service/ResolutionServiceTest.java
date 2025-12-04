package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.ResolutionDTO;
import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ResolutionService.
 * Tests extension point resolution logic.
 */
@ExtendWith(MockitoExtension.class)
class ResolutionServiceTest {

    @Mock
    private ExtensionBindingRepository bindingRepository;

    @Mock
    private HealthCheckService healthCheckService;

    @InjectMocks
    private ResolutionService resolutionService;

    private Tenant testTenant;
    private Customization testCustomization;
    private ExtensionBinding testBinding;

    @BeforeEach
    void setUp() {
        // Setup tenant
        testTenant = Tenant.builder()
                .tenantId("tenant_001")
                .tenantName("TechCorp")
                .status("ACTIVE")
                .build();

        // Setup customization
        testCustomization = Customization.builder()
                .customizationId("tech-employee-validation")
                .name("TechCorp Employee Validation")
                .serviceEndpoint("http://localhost:8090/api/v1/employee/validate")
                .status("ACTIVE")
                .timeoutMs(3000)
                .retryCount(1)
                .build();

        // Setup binding
        testBinding = ExtensionBinding.builder()
                .id(1)
                .tenant(testTenant)
                .extensionPointKey("employee.validation.rules")
                .customization(testCustomization)
                .isActive(true)
                .fallbackPolicy("USE_DEFAULT")
                .priority(0)
                .build();
    }

    @Test
    @DisplayName("Should return CUSTOM resolution when binding exists")
    void resolve_WhenBindingExists_ShouldReturnCustomResolution() {
        // Given
        when(bindingRepository.findActiveBinding("tenant_001", "employee.validation.rules"))
                .thenReturn(Optional.of(testBinding));
        when(healthCheckService.isHealthy(testCustomization)).thenReturn(true);

        // When
        ResolutionDTO result = resolutionService.resolve("tenant_001", "employee.validation.rules");

        // Then
        assertThat(result.getType()).isEqualTo("CUSTOM");
        assertThat(result.getCustomizationId()).isEqualTo("tech-employee-validation");
        assertThat(result.getCustomizationEndpoint()).isEqualTo("http://localhost:8090/api/v1/employee/validate");
        assertThat(result.getTimeoutMs()).isEqualTo(3000);
        assertThat(result.getFallbackPolicy()).isEqualTo("USE_DEFAULT");
        assertThat(result.getHealthy()).isTrue();
    }

    @Test
    @DisplayName("Should return DEFAULT resolution when no binding exists")
    void resolve_WhenNoBindingExists_ShouldReturnDefaultResolution() {
        // Given
        when(bindingRepository.findActiveBinding("tenant_002", "employee.validation.rules"))
                .thenReturn(Optional.empty());

        // When
        ResolutionDTO result = resolutionService.resolve("tenant_002", "employee.validation.rules");

        // Then
        assertThat(result.getType()).isEqualTo("DEFAULT");
        assertThat(result.getCustomizationId()).isNull();
        assertThat(result.getCustomizationEndpoint()).isNull();
    }

    @Test
    @DisplayName("Should mark customization as unhealthy when health check fails")
    void resolve_WhenCustomizationUnhealthy_ShouldMarkUnhealthy() {
        // Given
        when(bindingRepository.findActiveBinding("tenant_001", "employee.validation.rules"))
                .thenReturn(Optional.of(testBinding));
        when(healthCheckService.isHealthy(testCustomization)).thenReturn(false);

        // When
        ResolutionDTO result = resolutionService.resolve("tenant_001", "employee.validation.rules");

        // Then
        assertThat(result.getType()).isEqualTo("CUSTOM");
        assertThat(result.getHealthy()).isFalse();
    }

    @Test
    @DisplayName("Should use timeout override when specified")
    void resolve_WithTimeoutOverride_ShouldUseOverride() {
        // Given
        testBinding.setTimeoutOverrideMs(5000);  // Override timeout
        when(bindingRepository.findActiveBinding("tenant_001", "employee.validation.rules"))
                .thenReturn(Optional.of(testBinding));
        when(healthCheckService.isHealthy(testCustomization)).thenReturn(true);

        // When
        ResolutionDTO result = resolutionService.resolve("tenant_001", "employee.validation.rules");

        // Then
        assertThat(result.getTimeoutMs()).isEqualTo(5000);
    }

    @Test
    @DisplayName("resolveWithoutHealthCheck should skip health check")
    void resolveWithoutHealthCheck_ShouldSkipHealthCheck() {
        // Given
        when(bindingRepository.findActiveBinding("tenant_001", "employee.validation.rules"))
                .thenReturn(Optional.of(testBinding));

        // When
        ResolutionDTO result = resolutionService.resolveWithoutHealthCheck(
                "tenant_001", "employee.validation.rules");

        // Then
        assertThat(result.getType()).isEqualTo("CUSTOM");
        assertThat(result.getHealthy()).isTrue();  // Assumed healthy
    }

    @Test
    @DisplayName("hasBinding should return true when binding exists")
    void hasBinding_WhenExists_ShouldReturnTrue() {
        // Given
        when(bindingRepository.findActiveBinding("tenant_001", "employee.validation.rules"))
                .thenReturn(Optional.of(testBinding));

        // When
        boolean result = resolutionService.hasBinding("tenant_001", "employee.validation.rules");

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("hasBinding should return false when binding does not exist")
    void hasBinding_WhenNotExists_ShouldReturnFalse() {
        // Given
        when(bindingRepository.findActiveBinding("tenant_002", "unknown.extension"))
                .thenReturn(Optional.empty());

        // When
        boolean result = resolutionService.hasBinding("tenant_002", "unknown.extension");

        // Then
        assertThat(result).isFalse();
    }
}

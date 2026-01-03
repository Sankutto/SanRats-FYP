package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.BulkValidationResponse;
import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for bulk validation functionality in BindingService.
 */
@ExtendWith(MockitoExtension.class)
class BulkValidationServiceTest {

    @Mock
    private ExtensionBindingRepository bindingRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private ValidationService validationService;

    @Mock
    private SyncService syncService;

    @Mock
    private AuditService auditService;

    @Mock
    private com.sanrats.tabepm.repository.CustomizationRepository customizationRepository;

    @InjectMocks
    private BindingService bindingService;

    private Tenant testTenant;
    private Customization testCustomization1;
    private Customization testCustomization2;
    private ExtensionBinding testBinding1;
    private ExtensionBinding testBinding2;

    @BeforeEach
    void setUp() {
        // Setup test tenant
        testTenant = Tenant.builder()
                .tenantId("tenant_001")
                .tenantName("TechCorp")
                .status("ACTIVE")
                .build();

        // Setup test customizations
        testCustomization1 = Customization.builder()
                .customizationId("techcorp-employee-validation")
                .name("TechCorp Employee Validation")
                .serviceEndpoint("http://localhost:8091/api/customizations/employee/validation/execute")
                .status("ACTIVE")
                .timeoutMs(5000)
                .build();

        testCustomization2 = Customization.builder()
                .customizationId("techcorp-leave-balance")
                .name("TechCorp Leave Balance")
                .serviceEndpoint("http://localhost:8091/api/customizations/leave/balance/execute")
                .status("ACTIVE")
                .timeoutMs(5000)
                .build();

        // Setup test bindings
        testBinding1 = ExtensionBinding.builder()
                .id(1)
                .tenant(testTenant)
                .extensionPointKey("employee.validation.rules")
                .customization(testCustomization1)
                .isActive(true)
                .fallbackPolicy("USE_DEFAULT")
                .build();

        testBinding2 = ExtensionBinding.builder()
                .id(2)
                .tenant(testTenant)
                .extensionPointKey("leave.balance.calculation")
                .customization(testCustomization2)
                .isActive(true)
                .fallbackPolicy("USE_DEFAULT")
                .build();
    }

    @Nested
    @DisplayName("validateBulkAccess")
    class ValidateBulkAccessTests {

        @Test
        @DisplayName("Should return authorized when tenant has access to all customizations")
        void shouldReturnAuthorizedWhenAllCustomizationsAccessible() {
            // Given
            String tenantId = "tenant_001";
            List<String> customizationIds = List.of(
                    "techcorp-employee-validation",
                    "techcorp-leave-balance"
            );

            when(tenantRepository.existsById(tenantId)).thenReturn(true);
            when(bindingRepository.findActiveByTenantIdAndCustomizationIds(eq(tenantId), anyList()))
                    .thenReturn(List.of(testBinding1, testBinding2));

            // When
            BulkValidationResponse response = bindingService.validateBulkAccess(
                    tenantId, customizationIds, true);

            // Then
            assertThat(response.isAuthorized()).isTrue();
            assertThat(response.getTenantId()).isEqualTo(tenantId);
            assertThat(response.getBindings()).hasSize(2);
            assertThat(response.getMissingAccess()).isNull();
            assertThat(response.getRequestedCount()).isEqualTo(2);
            assertThat(response.getAuthorizedCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("Should return unauthorized when tenant is missing some customizations")
        void shouldReturnUnauthorizedWhenMissingCustomizations() {
            // Given
            String tenantId = "tenant_001";
            List<String> customizationIds = List.of(
                    "techcorp-employee-validation",
                    "techcorp-analytics-v2"  // This one doesn't exist
            );

            when(tenantRepository.existsById(tenantId)).thenReturn(true);
            when(bindingRepository.findActiveByTenantIdAndCustomizationIds(eq(tenantId), anyList()))
                    .thenReturn(List.of(testBinding1));  // Only one found

            // When
            BulkValidationResponse response = bindingService.validateBulkAccess(
                    tenantId, customizationIds, true);

            // Then
            assertThat(response.isAuthorized()).isFalse();
            assertThat(response.getTenantId()).isEqualTo(tenantId);
            assertThat(response.getBindings()).hasSize(1);
            assertThat(response.getMissingAccess()).containsExactly("techcorp-analytics-v2");
            assertThat(response.getRequestedCount()).isEqualTo(2);
            assertThat(response.getAuthorizedCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Should return unauthorized when tenant does not exist")
        void shouldReturnUnauthorizedWhenTenantNotFound() {
            // Given
            String tenantId = "nonexistent_tenant";
            List<String> customizationIds = List.of("techcorp-employee-validation");

            when(tenantRepository.existsById(tenantId)).thenReturn(false);

            // When
            BulkValidationResponse response = bindingService.validateBulkAccess(
                    tenantId, customizationIds, true);

            // Then
            assertThat(response.isAuthorized()).isFalse();
            assertThat(response.getTenantId()).isEqualTo(tenantId);
            assertThat(response.getBindings()).isEmpty();
            assertThat(response.getMissingAccess()).containsExactly("techcorp-employee-validation");
        }

        @Test
        @DisplayName("Should check all bindings when activeOnly is false")
        void shouldCheckAllBindingsWhenActiveOnlyFalse() {
            // Given
            String tenantId = "tenant_001";
            List<String> customizationIds = List.of("techcorp-employee-validation");

            // Binding is inactive
            testBinding1.setIsActive(false);

            when(tenantRepository.existsById(tenantId)).thenReturn(true);
            when(bindingRepository.findByTenantIdAndCustomizationIds(eq(tenantId), anyList()))
                    .thenReturn(List.of(testBinding1));

            // When
            BulkValidationResponse response = bindingService.validateBulkAccess(
                    tenantId, customizationIds, false);

            // Then
            assertThat(response.isAuthorized()).isTrue();
            assertThat(response.getBindings()).hasSize(1);
            assertThat(response.getBindings().get(0).isActive()).isFalse();
        }

        @Test
        @DisplayName("Should return correct customization details")
        void shouldReturnCorrectCustomizationDetails() {
            // Given
            String tenantId = "tenant_001";
            List<String> customizationIds = List.of("techcorp-employee-validation");

            when(tenantRepository.existsById(tenantId)).thenReturn(true);
            when(bindingRepository.findActiveByTenantIdAndCustomizationIds(eq(tenantId), anyList()))
                    .thenReturn(List.of(testBinding1));

            // When
            BulkValidationResponse response = bindingService.validateBulkAccess(
                    tenantId, customizationIds, true);

            // Then
            assertThat(response.getBindings()).hasSize(1);
            
            BulkValidationResponse.CustomizationAccess access = response.getBindings().get(0);
            assertThat(access.getCustomizationId()).isEqualTo("techcorp-employee-validation");
            assertThat(access.getCustomizationName()).isEqualTo("TechCorp Employee Validation");
            assertThat(access.getExtensionPointKey()).isEqualTo("employee.validation.rules");
            assertThat(access.getServiceEndpoint()).isEqualTo("http://localhost:8091/api/customizations/employee/validation/execute");
            assertThat(access.getFallbackPolicy()).isEqualTo("USE_DEFAULT");
            assertThat(access.isActive()).isTrue();
        }

        @Test
        @DisplayName("Should handle empty customization list")
        void shouldHandleEmptyCustomizationList() {
            // Given
            String tenantId = "tenant_001";
            List<String> customizationIds = List.of();

            when(tenantRepository.existsById(tenantId)).thenReturn(true);
            when(bindingRepository.findActiveByTenantIdAndCustomizationIds(eq(tenantId), anyList()))
                    .thenReturn(List.of());

            // When
            BulkValidationResponse response = bindingService.validateBulkAccess(
                    tenantId, customizationIds, true);

            // Then
            assertThat(response.isAuthorized()).isTrue();
            assertThat(response.getBindings()).isEmpty();
            assertThat(response.getRequestedCount()).isEqualTo(0);
        }
    }
}

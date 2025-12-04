package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.TenantDTO;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TenantService.
 */
@ExtendWith(MockitoExtension.class)
class TenantServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private TenantService tenantService;

    private Tenant testTenant;

    @BeforeEach
    void setUp() {
        testTenant = Tenant.builder()
                .tenantId("tenant_001")
                .tenantName("Test Tenant")
                .industry("Technology")
                .schemaName("tenant_001")
                .status("ACTIVE")
                .planTier("ENTERPRISE")
                .config(Map.of("feature1", true))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("getAllTenants should return all tenants")
    void getAllTenants_ShouldReturnAllTenants() {
        // Given
        when(tenantRepository.findAll()).thenReturn(Arrays.asList(testTenant));

        // When
        List<TenantDTO> result = tenantService.getAllTenants();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTenantId()).isEqualTo("tenant_001");
        verify(tenantRepository).findAll();
    }

    @Test
    @DisplayName("getTenant should return tenant when found")
    void getTenant_WhenFound_ShouldReturnTenant() {
        // Given
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(testTenant));

        // When
        TenantDTO result = tenantService.getTenant("tenant_001");

        // Then
        assertThat(result.getTenantId()).isEqualTo("tenant_001");
        assertThat(result.getTenantName()).isEqualTo("Test Tenant");
    }

    @Test
    @DisplayName("getTenant should throw exception when not found")
    void getTenant_WhenNotFound_ShouldThrowException() {
        // Given
        when(tenantRepository.findById("unknown")).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> tenantService.getTenant("unknown"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Tenant not found");
    }

    @Test
    @DisplayName("createTenant should create and return tenant")
    void createTenant_WithValidRequest_ShouldCreateTenant() {
        // Given
        TenantDTO.CreateRequest request = TenantDTO.CreateRequest.builder()
                .tenantId("new_tenant")
                .tenantName("New Tenant")
                .industry("Healthcare")
                .planTier("STANDARD")
                .build();

        when(tenantRepository.existsById("new_tenant")).thenReturn(false);
        when(tenantRepository.findBySchemaName("new_tenant")).thenReturn(Optional.empty());
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(i -> i.getArgument(0));

        // When
        TenantDTO result = tenantService.createTenant(request, "admin");

        // Then
        assertThat(result.getTenantId()).isEqualTo("new_tenant");
        assertThat(result.getTenantName()).isEqualTo("New Tenant");
        verify(tenantRepository).save(any(Tenant.class));
        verify(auditService).logCreate(any(), eq("new_tenant"), any(), eq("admin"));
    }

    @Test
    @DisplayName("createTenant should throw exception for duplicate tenant ID")
    void createTenant_WithDuplicateId_ShouldThrowException() {
        // Given
        TenantDTO.CreateRequest request = TenantDTO.CreateRequest.builder()
                .tenantId("tenant_001")
                .tenantName("Duplicate Tenant")
                .build();

        when(tenantRepository.existsById("tenant_001")).thenReturn(true);

        // When/Then
        assertThatThrownBy(() -> tenantService.createTenant(request, "admin"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Tenant already exists");
    }

    @Test
    @DisplayName("updateTenant should update and return tenant")
    void updateTenant_WithValidRequest_ShouldUpdateTenant() {
        // Given
        TenantDTO.UpdateRequest request = TenantDTO.UpdateRequest.builder()
                .tenantName("Updated Name")
                .industry("Finance")
                .build();

        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(testTenant));
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(i -> i.getArgument(0));

        // When
        TenantDTO result = tenantService.updateTenant("tenant_001", request, "admin");

        // Then
        assertThat(result.getTenantName()).isEqualTo("Updated Name");
        assertThat(result.getIndustry()).isEqualTo("Finance");
        verify(auditService).logUpdate(any(), eq("tenant_001"), any(), any(), eq("admin"));
    }

    @Test
    @DisplayName("deleteTenant should deactivate tenant")
    void deleteTenant_ShouldDeactivateTenant() {
        // Given
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(testTenant));
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(i -> i.getArgument(0));

        // When
        tenantService.deleteTenant("tenant_001", "admin");

        // Then
        assertThat(testTenant.getStatus()).isEqualTo("INACTIVE");
        verify(auditService).logDeactivate(any(), eq("tenant_001"), eq("admin"));
    }

    @Test
    @DisplayName("activateTenant should set status to ACTIVE")
    void activateTenant_ShouldActivateTenant() {
        // Given
        testTenant.setStatus("INACTIVE");
        when(tenantRepository.findById("tenant_001")).thenReturn(Optional.of(testTenant));
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(i -> i.getArgument(0));

        // When
        TenantDTO result = tenantService.activateTenant("tenant_001", "admin");

        // Then
        assertThat(result.getStatus()).isEqualTo("ACTIVE");
        verify(auditService).logActivate(any(), eq("tenant_001"), eq("admin"));
    }

    @Test
    @DisplayName("existsAndActive should return true for active tenant")
    void existsAndActive_ForActiveTenant_ShouldReturnTrue() {
        // Given
        when(tenantRepository.existsAndActive("tenant_001")).thenReturn(true);

        // When
        boolean result = tenantService.existsAndActive("tenant_001");

        // Then
        assertThat(result).isTrue();
    }
}

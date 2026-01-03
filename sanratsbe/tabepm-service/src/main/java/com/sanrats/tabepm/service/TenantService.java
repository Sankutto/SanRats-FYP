package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.TenantDTO;
import com.sanrats.tabepm.entity.AuditLog;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.event.TenantEventPublisher;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for tenant management operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AuditService auditService;
    private final TenantEventPublisher eventPublisher;

    /**
     * Get all tenants.
     */
    @Transactional(readOnly = true)
    public List<TenantDTO> getAllTenants() {
        return tenantRepository.findAll().stream()
                .map(TenantDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get all active tenants.
     */
    @Transactional(readOnly = true)
    public List<TenantDTO> getActiveTenants() {
        return tenantRepository.findAllActive().stream()
                .map(TenantDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get tenant by ID.
     */
    @Transactional(readOnly = true)
    public TenantDTO getTenant(String tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        return TenantDTO.fromEntity(tenant);
    }

    /**
     * Create a new tenant.
     */
    @Transactional
    public TenantDTO createTenant(TenantDTO.CreateRequest request, String performedBy) {
        // Validate tenant doesn't already exist
        if (tenantRepository.existsById(request.getTenantId())) {
            throw new ValidationException("Tenant already exists: " + request.getTenantId());
        }

        // Validate schema name is unique
        String schemaName = request.getSchemaName() != null ? request.getSchemaName() : request.getTenantId();
        if (tenantRepository.findBySchemaName(schemaName).isPresent()) {
            throw new ValidationException("Schema name already in use: " + schemaName);
        }

        // Validate customization key is unique
        String customizationKey = request.getCustomizationKey() != null
                ? request.getCustomizationKey()
                : request.getTenantId() + "-default-v1";
        if (tenantRepository.existsByCustomizationKey(customizationKey)) {
            throw new ValidationException("Customization key already in use: " + customizationKey);
        }

        Tenant tenant = request.toEntity();
        tenant = tenantRepository.save(tenant);

        log.info("Created tenant: {} with customization key: {} by {}",
                tenant.getTenantId(), tenant.getCustomizationKey(), performedBy);
        auditService.logCreate(AuditLog.EntityType.TENANT, tenant.getTenantId(), tenant, performedBy);

        // Publish tenant created event
        try {
            eventPublisher.publishTenantCreated(
                    tenant.getTenantId(),
                    tenant.getTenantName(),
                    tenant.getCustomizationKey(),
                    tenant.getStatus(),
                    tenant.getPlanTier(),
                    tenant.getIndustry(),
                    tenant.getConfig(),
                    performedBy
            );
        } catch (Exception e) {
            log.error("Failed to publish tenant created event for tenant: {}", tenant.getTenantId(), e);
            // Don't fail the transaction, just log the error
        }

        return TenantDTO.fromEntity(tenant);
    }

    /**
     * Update an existing tenant.
     */
    @Transactional
    public TenantDTO updateTenant(String tenantId, TenantDTO.UpdateRequest request, String performedBy) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        Tenant oldTenant = Tenant.builder()
                .tenantId(tenant.getTenantId())
                .tenantName(tenant.getTenantName())
                .industry(tenant.getIndustry())
                .status(tenant.getStatus())
                .planTier(tenant.getPlanTier())
                .customizationKey(tenant.getCustomizationKey())
                .config(tenant.getConfig())
                .build();

        // Update fields if provided
        if (request.getTenantName() != null) {
            tenant.setTenantName(request.getTenantName());
        }
        if (request.getIndustry() != null) {
            tenant.setIndustry(request.getIndustry());
        }
        if (request.getStatus() != null) {
            validateStatus(request.getStatus());
            tenant.setStatus(request.getStatus());
        }
        if (request.getPlanTier() != null) {
            tenant.setPlanTier(request.getPlanTier());
        }
        if (request.getCustomizationKey() != null &&
                !request.getCustomizationKey().equals(tenant.getCustomizationKey())) {
            // Validate new customization key is unique
            if (tenantRepository.existsByCustomizationKey(request.getCustomizationKey())) {
                throw new ValidationException("Customization key already in use: " + request.getCustomizationKey());
            }
            tenant.setCustomizationKey(request.getCustomizationKey());
            log.info("Updated customization key for tenant {} from {} to {}",
                    tenantId, oldTenant.getCustomizationKey(), request.getCustomizationKey());
        }
        if (request.getConfig() != null) {
            tenant.setConfig(request.getConfig());
        }

        tenant = tenantRepository.save(tenant);

        log.info("Updated tenant: {} by {}", tenantId, performedBy);
        auditService.logUpdate(AuditLog.EntityType.TENANT, tenantId, oldTenant, tenant, performedBy);

        // Publish tenant updated event
        try {
            eventPublisher.publishTenantUpdated(
                    tenant.getTenantId(),
                    tenant.getTenantName(),
                    tenant.getCustomizationKey(),
                    tenant.getStatus(),
                    tenant.getPlanTier(),
                    tenant.getIndustry(),
                    tenant.getConfig(),
                    performedBy
            );
        } catch (Exception e) {
            log.error("Failed to publish tenant updated event for tenant: {}", tenant.getTenantId(), e);
            // Don't fail the transaction, just log the error
        }

        // Publish tenant deleted event
        try {
            eventPublisher.publishTenantDeleted(tenantId, performedBy);
        } catch (Exception e) {
            log.error("Failed to publish tenant deleted event for tenant: {}", tenantId, e);
            // Don't fail the transaction, just log the error
        }

        return TenantDTO.fromEntity(tenant);
    }

    /**
     * Delete a tenant (soft delete by setting status to INACTIVE).
     */
    @Transactional
    public void deleteTenant(String tenantId, String performedBy) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        tenant.setStatus("INACTIVE");
        tenantRepository.save(tenant);

        log.info("Deactivated tenant: {} by {}", tenantId, performedBy);
        auditService.logDeactivate(AuditLog.EntityType.TENANT, tenantId, performedBy);
    }

    /**
     * Activate a tenant.
     */
    @Transactional
    public TenantDTO activateTenant(String tenantId, String performedBy) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        tenant.setStatus("ACTIVE");
        tenant = tenantRepository.save(tenant);

        log.info("Activated tenant: {} by {}", tenantId, performedBy);
        auditService.logActivate(AuditLog.EntityType.TENANT, tenantId, performedBy);

        return TenantDTO.fromEntity(tenant);
    }

    /**
     * Check if tenant exists and is active.
     */
    @Transactional(readOnly = true)
    public boolean existsAndActive(String tenantId) {
        return tenantRepository.existsAndActive(tenantId);
    }

    /**
     * Get tenants by industry.
     */
    @Transactional(readOnly = true)
    public List<TenantDTO> getTenantsByIndustry(String industry) {
        return tenantRepository.findByIndustry(industry).stream()
                .map(TenantDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Validate status value.
     */
    private void validateStatus(String status) {
        try {
            Tenant.Status.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid status: " + status +
                    ". Must be one of: ACTIVE, INACTIVE, SUSPENDED, PENDING");
        }
    }
}
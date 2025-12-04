package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.CustomizationDTO;
import com.sanrats.tabepm.entity.AuditLog;
import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.CustomizationRepository;
import com.sanrats.tabepm.repository.ExtensionPointRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for customization management operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomizationService {

    private final CustomizationRepository customizationRepository;
    private final TenantRepository tenantRepository;
    private final ExtensionPointRepository extensionPointRepository;
    private final AuditService auditService;

    /**
     * Get all customizations.
     */
    @Transactional(readOnly = true)
    public List<CustomizationDTO> getAllCustomizations() {
        return customizationRepository.findAll().stream()
                .map(CustomizationDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get all active customizations.
     */
    @Transactional(readOnly = true)
    public List<CustomizationDTO> getActiveCustomizations() {
        return customizationRepository.findAllActive().stream()
                .map(CustomizationDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get customization by ID.
     */
    @Transactional(readOnly = true)
    public CustomizationDTO getCustomization(String customizationId) {
        Customization customization = customizationRepository.findById(customizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customization not found: " + customizationId));
        return CustomizationDTO.fromEntity(customization);
    }

    /**
     * Get customizations for a specific extension point.
     */
    @Transactional(readOnly = true)
    public List<CustomizationDTO> getCustomizationsForExtensionPoint(String extensionPointKey) {
        return customizationRepository.findActiveBySupportedExtensionPoint(extensionPointKey).stream()
                .map(CustomizationDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get customizations owned by a tenant.
     */
    @Transactional(readOnly = true)
    public List<CustomizationDTO> getCustomizationsByOwner(String tenantId) {
        return customizationRepository.findByOwnerTenantId(tenantId).stream()
                .map(CustomizationDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Create a new customization.
     */
    @Transactional
    public CustomizationDTO createCustomization(CustomizationDTO.CreateRequest request, String performedBy) {
        // Validate customization doesn't already exist
        if (customizationRepository.existsById(request.getCustomizationId())) {
            throw new ValidationException("Customization already exists: " + request.getCustomizationId());
        }

        // Validate supported extension points exist
        validateExtensionPoints(request.getSupportedExtensionPoints());

        Customization customization = request.toEntity();

        // Set owner tenant if specified
        if (request.getOwnerTenantId() != null) {
            Tenant ownerTenant = tenantRepository.findById(request.getOwnerTenantId())
                    .orElseThrow(() -> new ValidationException("Owner tenant not found: " + request.getOwnerTenantId()));
            customization.setOwnerTenant(ownerTenant);
        }

        customization = customizationRepository.save(customization);

        log.info("Created customization: {} by {}", customization.getCustomizationId(), performedBy);
        auditService.logCreate(AuditLog.EntityType.CUSTOMIZATION, 
                customization.getCustomizationId(), customization, performedBy);

        return CustomizationDTO.fromEntity(customization);
    }

    /**
     * Update an existing customization.
     */
    @Transactional
    public CustomizationDTO updateCustomization(String customizationId, 
                                                 CustomizationDTO.UpdateRequest request,
                                                 String performedBy) {
        Customization customization = customizationRepository.findById(customizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customization not found: " + customizationId));

        Customization oldCustomization = Customization.builder()
                .customizationId(customization.getCustomizationId())
                .name(customization.getName())
                .serviceEndpoint(customization.getServiceEndpoint())
                .status(customization.getStatus())
                .build();

        // Update fields if provided
        if (request.getName() != null) {
            customization.setName(request.getName());
        }
        if (request.getDescription() != null) {
            customization.setDescription(request.getDescription());
        }
        if (request.getServiceEndpoint() != null) {
            customization.setServiceEndpoint(request.getServiceEndpoint());
        }
        if (request.getHealthCheckEndpoint() != null) {
            customization.setHealthCheckEndpoint(request.getHealthCheckEndpoint());
        }
        if (request.getSupportedExtensionPoints() != null) {
            validateExtensionPoints(request.getSupportedExtensionPoints());
            customization.setSupportedExtensionPoints(request.getSupportedExtensionPoints());
        }
        if (request.getVersion() != null) {
            customization.setVersion(request.getVersion());
        }
        if (request.getStatus() != null) {
            validateStatus(request.getStatus());
            customization.setStatus(request.getStatus());
        }
        if (request.getTimeoutMs() != null) {
            customization.setTimeoutMs(request.getTimeoutMs());
        }
        if (request.getRetryCount() != null) {
            customization.setRetryCount(request.getRetryCount());
        }
        if (request.getConfig() != null) {
            customization.setConfig(request.getConfig());
        }
        if (request.getUiHints() != null) {
            customization.setUiHints(request.getUiHints());
        }

        customization = customizationRepository.save(customization);

        log.info("Updated customization: {} by {}", customizationId, performedBy);
        auditService.logUpdate(AuditLog.EntityType.CUSTOMIZATION, customizationId, 
                oldCustomization, customization, performedBy);

        return CustomizationDTO.fromEntity(customization);
    }

    /**
     * Deactivate a customization (soft delete).
     */
    @Transactional
    public void deactivateCustomization(String customizationId, String performedBy) {
        Customization customization = customizationRepository.findById(customizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customization not found: " + customizationId));

        customization.setStatus("DISABLED");
        customizationRepository.save(customization);

        log.info("Deactivated customization: {} by {}", customizationId, performedBy);
        auditService.logDeactivate(AuditLog.EntityType.CUSTOMIZATION, customizationId, performedBy);
    }

    /**
     * Activate a customization.
     */
    @Transactional
    public CustomizationDTO activateCustomization(String customizationId, String performedBy) {
        Customization customization = customizationRepository.findById(customizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customization not found: " + customizationId));

        customization.setStatus("ACTIVE");
        customization = customizationRepository.save(customization);

        log.info("Activated customization: {} by {}", customizationId, performedBy);
        auditService.logActivate(AuditLog.EntityType.CUSTOMIZATION, customizationId, performedBy);

        return CustomizationDTO.fromEntity(customization);
    }

    /**
     * Check if customization exists and is active.
     */
    @Transactional(readOnly = true)
    public boolean existsAndActive(String customizationId) {
        return customizationRepository.existsAndActive(customizationId);
    }

    /**
     * Validate that all extension points exist.
     */
    private void validateExtensionPoints(List<String> extensionPointKeys) {
        for (String key : extensionPointKeys) {
            if (!extensionPointRepository.existsByExtensionPointKey(key)) {
                throw new ValidationException("Extension point not found: " + key);
            }
        }
    }

    /**
     * Validate status value.
     */
    private void validateStatus(String status) {
        try {
            Customization.Status.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid status: " + status + 
                    ". Must be one of: PENDING, ACTIVE, DEPRECATED, DISABLED");
        }
    }
}

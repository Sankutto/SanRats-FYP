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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service for validating bindings and other TABEPM operations.
 * Implements the validation rules defined in the implementation plan.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ValidationService {

    private final TenantRepository tenantRepository;
    private final ExtensionPointRepository extensionPointRepository;
    private final CustomizationRepository customizationRepository;
    private final ExtensionBindingRepository bindingRepository;

    /**
     * Validate a binding creation request.
     * 
     * Rules:
     * 1. Unique Binding - One binding per tenant per extension point
     * 2. Valid References - Tenant, Extension Point, Customization must exist
     * 3. Compatible Extension Point - Customization must support the extension point
     * 4. Active Status - Only active customizations can be bound
     * 5. Fallback Required - Every binding must have a fallback policy
     */
    @Transactional(readOnly = true)
    public void validateBindingCreation(BindingDTO.CreateRequest request) {
        List<String> errors = new ArrayList<>();

        // 1. Check tenant exists and is active
        Optional<Tenant> tenant = tenantRepository.findById(request.getTenantId());
        if (tenant.isEmpty()) {
            errors.add("Tenant not found: " + request.getTenantId());
        } else if (!tenant.get().isActive()) {
            errors.add("Tenant is not active: " + request.getTenantId());
        }

        // 2. Check extension point exists and is active
        Optional<ExtensionPoint> extensionPoint = extensionPointRepository
                .findByExtensionPointKey(request.getExtensionPointKey());
        if (extensionPoint.isEmpty()) {
            errors.add("Extension point not found: " + request.getExtensionPointKey());
        } else if (!extensionPoint.get().getIsActive()) {
            errors.add("Extension point is not active: " + request.getExtensionPointKey());
        }

        // 3. Check customization exists and is active
        Optional<Customization> customization = customizationRepository
                .findById(request.getCustomizationId());
        if (customization.isEmpty()) {
            errors.add("Customization not found: " + request.getCustomizationId());
        } else {
            Customization c = customization.get();
            
            // 4. Check customization is active
            if (!c.isActive()) {
                errors.add("Customization is not active: " + request.getCustomizationId());
            }
            
            // 5. Check customization supports the extension point
            if (!c.supportsExtensionPoint(request.getExtensionPointKey())) {
                errors.add("Customization '" + request.getCustomizationId() + 
                          "' does not support extension point '" + request.getExtensionPointKey() + "'");
            }
        }

        // 6. Check for duplicate binding
        if (bindingRepository.existsByTenantTenantIdAndExtensionPointKey(
                request.getTenantId(), request.getExtensionPointKey())) {
            errors.add("Binding already exists for tenant '" + request.getTenantId() + 
                      "' and extension point '" + request.getExtensionPointKey() + "'");
        }

        // 7. Validate fallback policy
        if (request.getFallbackPolicy() != null) {
            if (!isValidFallbackPolicy(request.getFallbackPolicy())) {
                errors.add("Invalid fallback policy: " + request.getFallbackPolicy() +
                          ". Must be one of: USE_DEFAULT, FAIL, RETRY, SKIP");
            }
        }

        // Throw if any validation errors
        if (!errors.isEmpty()) {
            throw new ValidationException("Binding validation failed", errors);
        }

        log.debug("Binding validation passed for tenant={}, extensionPoint={}, customization={}",
                request.getTenantId(), request.getExtensionPointKey(), request.getCustomizationId());
    }

    /**
     * Validate a binding update request.
     */
    @Transactional(readOnly = true)
    public void validateBindingUpdate(Integer bindingId, BindingDTO.UpdateRequest request) {
        List<String> errors = new ArrayList<>();

        // If changing customization, validate the new one
        if (request.getCustomizationId() != null) {
            Optional<Customization> customization = customizationRepository
                    .findById(request.getCustomizationId());
            if (customization.isEmpty()) {
                errors.add("Customization not found: " + request.getCustomizationId());
            } else if (!customization.get().isActive()) {
                errors.add("Customization is not active: " + request.getCustomizationId());
            }
        }

        // Validate fallback policy if provided
        if (request.getFallbackPolicy() != null) {
            if (!isValidFallbackPolicy(request.getFallbackPolicy())) {
                errors.add("Invalid fallback policy: " + request.getFallbackPolicy());
            }
        }

        if (!errors.isEmpty()) {
            throw new ValidationException("Binding update validation failed", errors);
        }
    }

    /**
     * Validate tenant exists and is active.
     */
    @Transactional(readOnly = true)
    public void validateTenantActive(String tenantId) {
        if (!tenantRepository.existsAndActive(tenantId)) {
            throw new ValidationException("Tenant not found or not active: " + tenantId);
        }
    }

    /**
     * Validate extension point exists and is active.
     */
    @Transactional(readOnly = true)
    public void validateExtensionPointActive(String extensionPointKey) {
        if (extensionPointRepository.findActiveByKey(extensionPointKey).isEmpty()) {
            throw new ValidationException("Extension point not found or not active: " + extensionPointKey);
        }
    }

    /**
     * Validate customization exists and is active.
     */
    @Transactional(readOnly = true)
    public void validateCustomizationActive(String customizationId) {
        if (!customizationRepository.existsAndActive(customizationId)) {
            throw new ValidationException("Customization not found or not active: " + customizationId);
        }
    }

    /**
     * Check if fallback policy is valid.
     */
    private boolean isValidFallbackPolicy(String policy) {
        return policy.equals("USE_DEFAULT") || 
               policy.equals("FAIL") || 
               policy.equals("RETRY") || 
               policy.equals("SKIP");
    }
}

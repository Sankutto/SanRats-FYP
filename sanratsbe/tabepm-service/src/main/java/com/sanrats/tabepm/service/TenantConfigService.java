package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.TenantConfigDTO;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.entity.ExtensionPoint;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import com.sanrats.tabepm.repository.ExtensionPointRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service for aggregating tenant configuration for the frontend.
 * Returns all active customizations with UI hints for rendering.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantConfigService {

    private final TenantRepository tenantRepository;
    private final ExtensionBindingRepository bindingRepository;
    private final ExtensionPointRepository extensionPointRepository;

    /**
     * Get full configuration for a tenant.
     * This is what the frontend uses to know how to render tenant-specific UI.
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "tenantConfigs", key = "#tenantId", unless = "#result == null")
    public TenantConfigDTO getTenantConfiguration(String tenantId) {
        log.debug("Getting configuration for tenant: {}", tenantId);

        // Get tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        // Get active bindings for this tenant
        List<ExtensionBinding> bindings = bindingRepository.findActiveByTenantId(tenantId);

        // Convert to configuration list
        List<TenantConfigDTO.CustomizationConfig> configurations = bindings.stream()
                .map(this::toCustomizationConfig)
                .collect(Collectors.toList());

        return TenantConfigDTO.builder()
                .tenantId(tenant.getTenantId())
                .tenantName(tenant.getTenantName())
                .industry(tenant.getIndustry())
                .planTier(tenant.getPlanTier())
                .config(tenant.getConfig())
                .configurations(configurations)
                .build();
    }

    /**
     * Get configuration summary for a tenant.
     */
    @Transactional(readOnly = true)
    public TenantConfigDTO.Summary getTenantConfigurationSummary(String tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        List<ExtensionBinding> bindings = bindingRepository.findActiveByTenantId(tenantId);

        List<String> extensionPoints = bindings.stream()
                .map(ExtensionBinding::getExtensionPointKey)
                .collect(Collectors.toList());

        return TenantConfigDTO.Summary.builder()
                .tenantId(tenant.getTenantId())
                .tenantName(tenant.getTenantName())
                .activeCustomizations(bindings.size())
                .activeExtensionPoints(extensionPoints)
                .build();
    }

    /**
     * Get configuration for a specific extension point.
     */
    @Transactional(readOnly = true)
    public Optional<TenantConfigDTO.CustomizationConfig> getExtensionPointConfiguration(
            String tenantId, String extensionPointKey) {
        
        return bindingRepository.findActiveBinding(tenantId, extensionPointKey)
                .map(this::toCustomizationConfig);
    }

    /**
     * Convert a binding to a customization config.
     */
    private TenantConfigDTO.CustomizationConfig toCustomizationConfig(ExtensionBinding binding) {
        // Get extension point details
        ExtensionPoint ep = extensionPointRepository
                .findByExtensionPointKey(binding.getExtensionPointKey())
                .orElse(null);

        return TenantConfigDTO.CustomizationConfig.builder()
                .extensionPointKey(binding.getExtensionPointKey())
                .extensionPointDescription(ep != null ? ep.getDescription() : null)
                .executionMode(ep != null ? ep.getExecutionMode() : null)
                .customizationId(binding.getCustomization().getCustomizationId())
                .customizationName(binding.getCustomization().getName())
                .customizationDescription(binding.getCustomization().getDescription())
                .isActive(binding.getIsActive())
                .uiHints(binding.getCustomization().getUiHints())
                .features(binding.getCustomization().getConfig())
                .build();
    }
}

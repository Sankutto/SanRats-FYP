package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.ResolutionDTO;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Service for resolving extension points to customizations.
 * This is the core service called by the middleware to determine
 * which customization (if any) should be invoked for a tenant/extension point.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResolutionService {

    private final ExtensionBindingRepository bindingRepository;
    private final HealthCheckService healthCheckService;

    /**
     * Resolve an extension point for a tenant.
     * Returns the customization to invoke, or DEFAULT if no binding exists.
     * 
     * @param tenantId The tenant ID
     * @param extensionPointKey The extension point key
     * @return ResolutionDTO with type CUSTOM or DEFAULT
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "resolutions", key = "#tenantId + ':' + #extensionPointKey", 
               unless = "#result == null")
    public ResolutionDTO resolve(String tenantId, String extensionPointKey) {
        log.debug("Resolving extension point: tenant={}, key={}", tenantId, extensionPointKey);

        // Find active binding for this tenant and extension point
        Optional<ExtensionBinding> bindingOpt = bindingRepository.findActiveBinding(
                tenantId, extensionPointKey);

        if (bindingOpt.isEmpty()) {
            log.debug("No binding found for tenant={}, key={} - returning DEFAULT", 
                    tenantId, extensionPointKey);
            return ResolutionDTO.defaultResolution();
        }

        ExtensionBinding binding = bindingOpt.get();

        // Check customization health
        boolean healthy = healthCheckService.isHealthy(binding.getCustomization());

        log.debug("Found binding for tenant={}, key={}: customization={}, healthy={}",
                tenantId, extensionPointKey, binding.getCustomizationId(), healthy);

        return ResolutionDTO.fromBinding(binding, healthy);
    }

    /**
     * Resolve without health check (faster, for non-critical paths).
     */
    @Transactional(readOnly = true)
    public ResolutionDTO resolveWithoutHealthCheck(String tenantId, String extensionPointKey) {
        Optional<ExtensionBinding> bindingOpt = bindingRepository.findActiveBinding(
                tenantId, extensionPointKey);

        if (bindingOpt.isEmpty()) {
            return ResolutionDTO.defaultResolution();
        }

        return ResolutionDTO.fromBinding(bindingOpt.get(), true);
    }

    /**
     * Check if a binding exists for tenant/extension point.
     */
    @Transactional(readOnly = true)
    public boolean hasBinding(String tenantId, String extensionPointKey) {
        return bindingRepository.findActiveBinding(tenantId, extensionPointKey).isPresent();
    }
}

package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.SessionCustomizationDTO;
import com.sanrats.tabepm.dto.SessionCustomizationDTO.BindingInfo;
import com.sanrats.tabepm.dto.SessionCustomizationDTO.CustomizationKeyResponse;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.entity.ExtensionPoint;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import com.sanrats.tabepm.repository.ExtensionPointRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import com.sanrats.tabepm.service.config.ConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service for session-based customization operations.
 * 
 * This service provides APIs for:
 * 1. Getting customization key for a tenant (called after login)
 * 2. Getting all customizations/bindings for a session (called by SDK on first
 * request)
 * 
 * The session data is cached to reduce database lookups.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SessionCustomizationService {

        private final TenantRepository tenantRepository;
        private final ExtensionBindingRepository bindingRepository;
        private final ExtensionPointRepository extensionPointRepository;
        private final ConfigurationService configurationService;

        // Cache TTL in hours (session customizations are cached for this duration)
        private static final int SESSION_CACHE_TTL_HOURS = 24;

        /**
         * Get customization key for a tenant.
         * This is called by the auth service after successful login.
         * 
         * @param tenantId the tenant ID
         * @return customization key response with tenant info
         * @throws ResourceNotFoundException if tenant not found
         */
        public CustomizationKeyResponse getCustomizationKeyForTenant(String tenantId) {
                log.debug("Getting customization key for tenant: {}", tenantId);

                Tenant tenant = tenantRepository.findById(tenantId)
                                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

                if (!tenant.isActive()) {
                        throw new ResourceNotFoundException("Tenant is not active: " + tenantId);
                }

                return CustomizationKeyResponse.builder()
                                .tenantId(tenant.getTenantId())
                                .tenantName(tenant.getTenantName())
                                .customizationKey(tenant.getCustomizationKey())
                                .build();
        }

        /**
         * Get all session customizations by customization key.
         * This is called by the SDK on the first request to cache locally.
         * 
         * The result is cached in TABEPM to reduce database load.
         * SDK should also cache this data locally for the session.
         * 
         * @param customizationKey the customization key
         * @return session customization data with all bindings
         * @throws ResourceNotFoundException if customization key not found
         */
        @Cacheable(value = "sessionCustomizations", key = "#customizationKey")
        public SessionCustomizationDTO getSessionCustomizations(String customizationKey) {
                log.debug("Getting session customizations for key: {}", customizationKey);

                // Find tenant by customization key
                Tenant tenant = tenantRepository.findByCustomizationKey(customizationKey)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Invalid customization key: " + customizationKey));

                if (!tenant.isActive()) {
                        throw new ResourceNotFoundException("Tenant is not active for key: " + customizationKey);
                }

                // Get all active bindings for this tenant
                List<ExtensionBinding> bindings = bindingRepository.findActiveByTenantId(tenant.getTenantId());

                // Get extension points for context templates
                Map<String, ExtensionPoint> extensionPointMap = extensionPointRepository.findAll()
                                .stream()
                                .collect(Collectors.toMap(ExtensionPoint::getExtensionPointKey, ep -> ep));

                // Convert bindings to BindingInfo
                List<BindingInfo> bindingInfos = bindings.stream()
                                .map(binding -> toBindingInfo(binding, extensionPointMap))
                                .collect(Collectors.toList());

                // Get tenant configurations (merged defaults + overrides)
                Map<String, String> configurations = configurationService
                                .getSimplifiedConfiguration(tenant.getTenantId());

                LocalDateTime now = LocalDateTime.now();

                return SessionCustomizationDTO.builder()
                                .tenantId(tenant.getTenantId())
                                .tenantName(tenant.getTenantName())
                                .customizationKey(customizationKey)
                                .bindings(bindingInfos)
                                .configurations(configurations)
                                .cachedAt(now)
                                .expiresAt(now.plusHours(SESSION_CACHE_TTL_HOURS))
                                .bindingCount(bindingInfos.size())
                                .configurationCount(configurations.size())
                                .build();
        }

        /**
         * Validate if a customization key exists and is active.
         * Can be used by middleware to validate X-Customization-ID header.
         * 
         * @param customizationKey the customization key to validate
         * @return true if valid and active
         */
        public boolean isValidCustomizationKey(String customizationKey) {
                return tenantRepository.findByCustomizationKey(customizationKey)
                                .map(Tenant::isActive)
                                .orElse(false);
        }

        /**
         * Get tenant ID from customization key.
         * 
         * @param customizationKey the customization key
         * @return tenant ID
         * @throws ResourceNotFoundException if not found
         */
        public String getTenantIdFromCustomizationKey(String customizationKey) {
                return tenantRepository.findByCustomizationKey(customizationKey)
                                .map(Tenant::getTenantId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Invalid customization key: " + customizationKey));
        }

        /**
         * Convert ExtensionBinding entity to BindingInfo DTO.
         */
        private BindingInfo toBindingInfo(ExtensionBinding binding, Map<String, ExtensionPoint> extensionPointMap) {
                var customization = binding.getCustomization();
                ExtensionPoint extensionPoint = extensionPointMap.get(binding.getExtensionPointKey());

                // Determine timeout (use override if set, otherwise use customization default)
                Integer timeoutMs = binding.getTimeoutOverrideMs() != null
                                ? binding.getTimeoutOverrideMs()
                                : customization.getTimeoutMs();

                return BindingInfo.builder()
                                .extensionPointKey(binding.getExtensionPointKey())
                                .executionMode(extensionPoint != null ? extensionPoint.getExecutionMode() : "BEFORE")
                                .customizationId(customization.getCustomizationId())
                                .customizationName(customization.getName())
                                .customizationEndpoint(customization.getServiceEndpoint())
                                .timeoutMs(timeoutMs)
                                .retryCount(customization.getRetryCount())
                                .fallbackPolicy(binding.getFallbackPolicy())
                                .priority(binding.getPriority())
                                .healthy(isCustomizationHealthy(customization.getCustomizationId()))
                                .contextTemplate(extensionPoint != null ? extensionPoint.getContextTemplate() : null)
                                .build();
        }

        /**
         * Check if customization is healthy.
         * In a real implementation, this would check the health status from
         * HealthCheckService.
         * For now, we assume all customizations are healthy.
         */
        private Boolean isCustomizationHealthy(String customizationId) {
                // TODO: Integrate with HealthCheckService to get actual health status
                // For now, return true (healthy)
                return true;
        }
}
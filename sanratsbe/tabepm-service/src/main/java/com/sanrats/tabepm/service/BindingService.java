package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.BindingDTO;
import com.sanrats.tabepm.dto.BulkValidationResponse;
import com.sanrats.tabepm.entity.AuditLog;
import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.entity.ExtensionBinding;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.repository.CustomizationRepository;
import com.sanrats.tabepm.repository.ExtensionBindingRepository;
import com.sanrats.tabepm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service for extension binding management operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BindingService {

        private final ExtensionBindingRepository bindingRepository;
        private final TenantRepository tenantRepository;
        private final CustomizationRepository customizationRepository;
        private final ValidationService validationService;
        private final SyncService syncService;
        private final AuditService auditService;

        /**
         * Get all bindings.
         */
        @Transactional(readOnly = true)
        public List<BindingDTO> getAllBindings() {
                return bindingRepository.findAll().stream()
                                .map(BindingDTO::fromEntity)
                                .collect(Collectors.toList());
        }

        /**
         * Get all active bindings (for cache sync).
         */
        @Transactional(readOnly = true)
        public List<BindingDTO> getAllActiveBindings() {
                return bindingRepository.findAllActiveBindings().stream()
                                .map(BindingDTO::fromEntity)
                                .collect(Collectors.toList());
        }

        /**
         * Get binding by ID.
         */
        @Transactional(readOnly = true)
        public BindingDTO getBinding(Integer id) {
                ExtensionBinding binding = bindingRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Binding not found: " + id));
                return BindingDTO.fromEntity(binding);
        }

        /**
         * Get bindings for a tenant.
         */
        @Transactional(readOnly = true)
        public List<BindingDTO> getBindingsByTenant(String tenantId) {
                return bindingRepository.findByTenantId(tenantId).stream()
                                .map(BindingDTO::fromEntity)
                                .collect(Collectors.toList());
        }

        /**
         * Get active bindings for a tenant.
         */
        @Transactional(readOnly = true)
        public List<BindingDTO> getActiveBindingsByTenant(String tenantId) {
                return bindingRepository.findActiveByTenantId(tenantId).stream()
                                .map(BindingDTO::fromEntity)
                                .collect(Collectors.toList());
        }

        /**
         * Get bindings for an extension point.
         */
        @Transactional(readOnly = true)
        public List<BindingDTO> getBindingsByExtensionPoint(String extensionPointKey) {
                return bindingRepository.findByExtensionPointKey(extensionPointKey).stream()
                                .map(BindingDTO::fromEntity)
                                .collect(Collectors.toList());
        }

        /**
         * Create a new binding.
         */
        @Transactional
        public BindingDTO createBinding(BindingDTO.CreateRequest request, String performedBy) {
                // Validate the binding
                validationService.validateBindingCreation(request);

                // Get referenced entities
                Tenant tenant = tenantRepository.findById(request.getTenantId())
                                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
                Customization customization = customizationRepository.findById(request.getCustomizationId())
                                .orElseThrow(() -> new ResourceNotFoundException("Customization not found"));

                // Create binding
                ExtensionBinding binding = ExtensionBinding.builder()
                                .tenant(tenant)
                                .extensionPointKey(request.getExtensionPointKey())
                                .customization(customization)
                                .priority(request.getPriority() != null ? request.getPriority() : 0)
                                .isActive(true)
                                .fallbackPolicy(request.getFallbackPolicy() != null ? request.getFallbackPolicy()
                                                : "USE_DEFAULT")
                                .timeoutOverrideMs(request.getTimeoutOverrideMs())
                                .conditions(request.getConditions())
                                .build();

                binding = bindingRepository.save(binding);

                log.info("Created binding: tenant={}, extensionPoint={}, customization={} by {}",
                                request.getTenantId(), request.getExtensionPointKey(),
                                request.getCustomizationId(), performedBy);

                // Audit log
                auditService.logBind(request.getTenantId(), request.getExtensionPointKey(),
                                request.getCustomizationId(), performedBy);

                // Notify middleware
                syncService.notifyBindingCreated(binding);

                return BindingDTO.fromEntity(binding);
        }

        /**
         * Update an existing binding.
         */
        @Transactional
        public BindingDTO updateBinding(Integer id, BindingDTO.UpdateRequest request, String performedBy) {
                ExtensionBinding binding = bindingRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Binding not found: " + id));

                // Validate update
                validationService.validateBindingUpdate(id, request);

                // Store old state for audit
                String oldCustomizationId = binding.getCustomizationId();
                Boolean oldIsActive = binding.getIsActive();

                // Update fields if provided
                if (request.getCustomizationId() != null) {
                        Customization customization = customizationRepository.findById(request.getCustomizationId())
                                        .orElseThrow(() -> new ResourceNotFoundException("Customization not found"));
                        binding.setCustomization(customization);
                }
                if (request.getPriority() != null) {
                        binding.setPriority(request.getPriority());
                }
                if (request.getIsActive() != null) {
                        binding.setIsActive(request.getIsActive());
                }
                if (request.getFallbackPolicy() != null) {
                        binding.setFallbackPolicy(request.getFallbackPolicy());
                }
                if (request.getTimeoutOverrideMs() != null) {
                        binding.setTimeoutOverrideMs(request.getTimeoutOverrideMs());
                }
                if (request.getConditions() != null) {
                        binding.setConditions(request.getConditions());
                }

                binding = bindingRepository.save(binding);

                log.info("Updated binding: id={} by {}", id, performedBy);

                // Audit log
                auditService.logUpdate(AuditLog.EntityType.BINDING,
                                binding.getTenantId() + ":" + binding.getExtensionPointKey(),
                                null, binding, performedBy);

                // Notify middleware
                syncService.notifyBindingUpdated(binding);

                return BindingDTO.fromEntity(binding);
        }

        /**
         * Delete a binding.
         */
        @Transactional
        public void deleteBinding(Integer id, String performedBy) {
                ExtensionBinding binding = bindingRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Binding not found: " + id));

                String tenantId = binding.getTenantId();
                String extensionPointKey = binding.getExtensionPointKey();
                String customizationId = binding.getCustomizationId();

                bindingRepository.delete(binding);

                log.info("Deleted binding: tenant={}, extensionPoint={} by {}",
                                tenantId, extensionPointKey, performedBy);

                // Audit log
                auditService.logUnbind(tenantId, extensionPointKey, customizationId, performedBy);

                // Notify middleware
                syncService.notifyBindingDeleted(tenantId, extensionPointKey);
        }

        /**
         * Activate a binding.
         */
        @Transactional
        public BindingDTO activateBinding(Integer id, String performedBy) {
                ExtensionBinding binding = bindingRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Binding not found: " + id));

                binding.setIsActive(true);
                binding = bindingRepository.save(binding);

                log.info("Activated binding: id={} by {}", id, performedBy);
                auditService.logActivate(AuditLog.EntityType.BINDING,
                                binding.getTenantId() + ":" + binding.getExtensionPointKey(), performedBy);

                syncService.notifyBindingUpdated(binding);

                return BindingDTO.fromEntity(binding);
        }

        /**
         * Deactivate a binding.
         */
        @Transactional
        public BindingDTO deactivateBinding(Integer id, String performedBy) {
                ExtensionBinding binding = bindingRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Binding not found: " + id));

                binding.setIsActive(false);
                binding = bindingRepository.save(binding);

                log.info("Deactivated binding: id={} by {}", id, performedBy);
                auditService.logDeactivate(AuditLog.EntityType.BINDING,
                                binding.getTenantId() + ":" + binding.getExtensionPointKey(), performedBy);

                syncService.notifyBindingUpdated(binding);

                return BindingDTO.fromEntity(binding);
        }

        /**
         * Validate bulk customization access for a tenant.
         * Used by Go middleware to check if tenant has access to specific
         * customizations.
         * 
         * @param tenantId         The tenant to validate
         * @param customizationIds List of customization IDs to check access for
         * @param activeOnly       If true, only check active bindings
         * @return BulkValidationResponse with authorization status and binding details
         */
        @Transactional(readOnly = true)
        public BulkValidationResponse validateBulkAccess(String tenantId,
                        List<String> customizationIds,
                        boolean activeOnly) {
                log.debug("Validating bulk access: tenant={}, customizations={}, activeOnly={}",
                                tenantId, customizationIds, activeOnly);

                // Verify tenant exists
                if (!tenantRepository.existsById(tenantId)) {
                        log.warn("Bulk validation failed: tenant not found: {}", tenantId);
                        return BulkValidationResponse.unauthorized(
                                        tenantId,
                                        List.of(),
                                        customizationIds,
                                        customizationIds.size());
                }

                // Fetch bindings for the requested customizations
                List<ExtensionBinding> bindings = activeOnly
                                ? bindingRepository.findActiveByTenantIdAndCustomizationIds(tenantId, customizationIds)
                                : bindingRepository.findByTenantIdAndCustomizationIds(tenantId, customizationIds);

                // Build the response
                List<BulkValidationResponse.CustomizationAccess> accessList = bindings.stream()
                                .map(this::toCustomizationAccess)
                                .collect(Collectors.toList());

                // Find which customizations are missing
                Set<String> foundCustomizationIds = bindings.stream()
                                .map(b -> b.getCustomization().getCustomizationId())
                                .collect(Collectors.toSet());

                List<String> missingAccess = customizationIds.stream()
                                .filter(id -> !foundCustomizationIds.contains(id))
                                .collect(Collectors.toList());

                // All requested customizations must be found for authorization
                boolean authorized = missingAccess.isEmpty();

                if (authorized) {
                        log.debug("Bulk validation successful: tenant={}, authorizedCount={}",
                                        tenantId, accessList.size());
                        return BulkValidationResponse.authorized(tenantId, accessList);
                } else {
                        log.debug("Bulk validation failed: tenant={}, missing={}",
                                        tenantId, missingAccess);
                        return BulkValidationResponse.unauthorized(
                                        tenantId,
                                        accessList,
                                        missingAccess,
                                        customizationIds.size());
                }
        }

        /**
         * Convert ExtensionBinding to CustomizationAccess DTO.
         */
        private BulkValidationResponse.CustomizationAccess toCustomizationAccess(ExtensionBinding binding) {
                Customization customization = binding.getCustomization();

                return BulkValidationResponse.CustomizationAccess.builder()
                                .customizationId(customization.getCustomizationId())
                                .customizationName(customization.getName())
                                .isActive(binding.getIsActive() && customization.isActive())
                                .extensionPointKey(binding.getExtensionPointKey())
                                .serviceEndpoint(customization.getServiceEndpoint())
                                .timeoutMs(binding.getEffectiveTimeoutMs())
                                .fallbackPolicy(binding.getFallbackPolicy())
                                .build();
        }
}
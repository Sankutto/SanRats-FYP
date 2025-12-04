package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.ExtensionPointDTO;
import com.sanrats.tabepm.entity.AuditLog;
import com.sanrats.tabepm.entity.ExtensionPoint;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.ExtensionPointRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for extension point management operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExtensionPointService {

    private final ExtensionPointRepository extensionPointRepository;
    private final AuditService auditService;

    /**
     * Get all extension points.
     */
    @Transactional(readOnly = true)
    public List<ExtensionPointDTO> getAllExtensionPoints() {
        return extensionPointRepository.findAll().stream()
                .map(ExtensionPointDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get all active extension points.
     */
    @Transactional(readOnly = true)
    public List<ExtensionPointDTO> getActiveExtensionPoints() {
        return extensionPointRepository.findByIsActiveTrue().stream()
                .map(ExtensionPointDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get extension point by ID.
     */
    @Transactional(readOnly = true)
    public ExtensionPointDTO getExtensionPoint(Integer id) {
        ExtensionPoint ep = extensionPointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Extension point not found: " + id));
        return ExtensionPointDTO.fromEntity(ep);
    }

    /**
     * Get extension point by key.
     */
    @Transactional(readOnly = true)
    public ExtensionPointDTO getExtensionPointByKey(String key) {
        ExtensionPoint ep = extensionPointRepository.findByExtensionPointKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Extension point not found: " + key));
        return ExtensionPointDTO.fromEntity(ep);
    }

    /**
     * Get extension points by service name.
     */
    @Transactional(readOnly = true)
    public List<ExtensionPointDTO> getExtensionPointsByService(String serviceName) {
        return extensionPointRepository.findByServiceName(serviceName).stream()
                .map(ExtensionPointDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Create a new extension point.
     */
    @Transactional
    public ExtensionPointDTO createExtensionPoint(ExtensionPointDTO.CreateRequest request, String performedBy) {
        // Validate key doesn't already exist
        if (extensionPointRepository.existsByExtensionPointKey(request.getExtensionPointKey())) {
            throw new ValidationException("Extension point already exists: " + request.getExtensionPointKey());
        }

        // Validate execution mode
        validateExecutionMode(request.getExecutionMode());

        ExtensionPoint ep = request.toEntity();
        ep = extensionPointRepository.save(ep);

        log.info("Created extension point: {} by {}", ep.getExtensionPointKey(), performedBy);
        auditService.logCreate(AuditLog.EntityType.EXTENSION_POINT, 
                ep.getExtensionPointKey(), ep, performedBy);

        return ExtensionPointDTO.fromEntity(ep);
    }

    /**
     * Update an existing extension point.
     */
    @Transactional
    public ExtensionPointDTO updateExtensionPoint(Integer id, ExtensionPointDTO.UpdateRequest request, 
                                                   String performedBy) {
        ExtensionPoint ep = extensionPointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Extension point not found: " + id));

        ExtensionPoint oldEp = ExtensionPoint.builder()
                .extensionPointKey(ep.getExtensionPointKey())
                .methodName(ep.getMethodName())
                .description(ep.getDescription())
                .defaultTimeoutMs(ep.getDefaultTimeoutMs())
                .isActive(ep.getIsActive())
                .build();

        // Update fields if provided
        if (request.getMethodName() != null) {
            ep.setMethodName(request.getMethodName());
        }
        if (request.getDescription() != null) {
            ep.setDescription(request.getDescription());
        }
        if (request.getInputSchema() != null) {
            ep.setInputSchema(request.getInputSchema());
        }
        if (request.getOutputSchema() != null) {
            ep.setOutputSchema(request.getOutputSchema());
        }
        if (request.getDefaultTimeoutMs() != null) {
            ep.setDefaultTimeoutMs(request.getDefaultTimeoutMs());
        }
        if (request.getIsActive() != null) {
            ep.setIsActive(request.getIsActive());
        }

        ep = extensionPointRepository.save(ep);

        log.info("Updated extension point: {} by {}", ep.getExtensionPointKey(), performedBy);
        auditService.logUpdate(AuditLog.EntityType.EXTENSION_POINT, 
                ep.getExtensionPointKey(), oldEp, ep, performedBy);

        return ExtensionPointDTO.fromEntity(ep);
    }

    /**
     * Activate an extension point.
     */
    @Transactional
    public ExtensionPointDTO activateExtensionPoint(Integer id, String performedBy) {
        ExtensionPoint ep = extensionPointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Extension point not found: " + id));

        ep.setIsActive(true);
        ep = extensionPointRepository.save(ep);

        log.info("Activated extension point: {} by {}", ep.getExtensionPointKey(), performedBy);
        auditService.logActivate(AuditLog.EntityType.EXTENSION_POINT, 
                ep.getExtensionPointKey(), performedBy);

        return ExtensionPointDTO.fromEntity(ep);
    }

    /**
     * Deactivate an extension point.
     */
    @Transactional
    public ExtensionPointDTO deactivateExtensionPoint(Integer id, String performedBy) {
        ExtensionPoint ep = extensionPointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Extension point not found: " + id));

        ep.setIsActive(false);
        ep = extensionPointRepository.save(ep);

        log.info("Deactivated extension point: {} by {}", ep.getExtensionPointKey(), performedBy);
        auditService.logDeactivate(AuditLog.EntityType.EXTENSION_POINT, 
                ep.getExtensionPointKey(), performedBy);

        return ExtensionPointDTO.fromEntity(ep);
    }

    /**
     * Check if extension point exists and is active.
     */
    @Transactional(readOnly = true)
    public boolean existsAndActive(String key) {
        return extensionPointRepository.findActiveByKey(key).isPresent();
    }

    /**
     * Validate execution mode value.
     */
    private void validateExecutionMode(String mode) {
        try {
            ExtensionPoint.ExecutionMode.valueOf(mode);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid execution mode: " + mode + 
                    ". Must be one of: BEFORE, AFTER, REPLACE");
        }
    }
}

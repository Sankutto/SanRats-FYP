package com.sanrats.tabepm.sdk.model;

import lombok.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Contains all customization bindings for a session (tenant).
 * 
 * <p>Cached locally by the SDK after the first request to avoid
 * repeated calls to TABEPM service.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionCustomizations {
    
    /**
     * Tenant ID this session belongs to.
     */
    private String tenantId;
    
    /**
     * Tenant name for display purposes.
     */
    private String tenantName;
    
    /**
     * The customization key used to identify this customization set.
     */
    private String customizationKey;
    
    /**
     * All active bindings for this tenant.
     */
    private List<BindingInfo> bindings;
    
    /**
     * When this data was cached by TABEPM.
     */
    private LocalDateTime cachedAt;
    
    /**
     * When this cache expires.
     */
    private LocalDateTime expiresAt;
    
    /**
     * Total number of active bindings.
     */
    private int bindingCount;
    
    /**
     * Bindings indexed by extension point key for fast lookup.
     */
    @Builder.Default
    private transient Map<String, BindingInfo> bindingMap = new HashMap<>();
    
    /**
     * Build the binding map from the bindings list.
     */
    public void buildBindingMap() {
        if (bindings != null) {
            bindingMap = new HashMap<>();
            for (BindingInfo binding : bindings) {
                bindingMap.put(binding.getExtensionPointKey(), binding);
            }
        }
    }
    
    /**
     * Get binding for a specific extension point.
     * 
     * @param extensionPointKey the extension point key
     * @return Optional containing the binding, or empty if not found
     */
    public Optional<BindingInfo> getBinding(String extensionPointKey) {
        if (bindingMap == null || bindingMap.isEmpty()) {
            buildBindingMap();
        }
        return Optional.ofNullable(bindingMap.get(extensionPointKey));
    }
    
    /**
     * Check if a binding exists for an extension point.
     * 
     * @param extensionPointKey the extension point key
     * @return true if binding exists
     */
    public boolean hasBinding(String extensionPointKey) {
        return getBinding(extensionPointKey).isPresent();
    }
    
    /**
     * Check if the cache has expired.
     * 
     * @return true if expired
     */
    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }
}

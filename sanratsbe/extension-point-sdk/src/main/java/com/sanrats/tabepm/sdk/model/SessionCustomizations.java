package com.sanrats.tabepm.sdk.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Session-level customizations cached by customization key.
 * Retrieved from TABEPM service at session start.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionCustomizations {

    private String customizationKey;
    private String tenantId;
    private String tenantName;
    private List<BindingInfo> bindings;

    /**
     * Quick lookup: extension point key -> binding info
     */
    private Map<String, BindingInfo> bindingMap;

    /**
     * Check if there's a binding for an extension point.
     */
    public boolean hasBinding(String extensionPointKey) {
        return bindingMap != null && bindingMap.containsKey(extensionPointKey);
    }

    /**
     * Get binding for an extension point.
     */
    public BindingInfo getBinding(String extensionPointKey) {
        return bindingMap != null ? bindingMap.get(extensionPointKey) : null;
    }
}
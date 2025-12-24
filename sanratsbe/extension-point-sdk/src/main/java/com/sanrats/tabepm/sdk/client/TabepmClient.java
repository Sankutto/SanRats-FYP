package com.sanrats.tabepm.sdk.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client for communicating with TABEPM service.
 */
@Component
public class TabepmClient {

    private static final Logger log = LoggerFactory.getLogger(TabepmClient.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final ExtensionPointSdkProperties properties;

    public TabepmClient(RestTemplate restTemplate,
            ObjectMapper objectMapper,
            ExtensionPointSdkProperties properties) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    /**
     * Fetch session customizations from TABEPM service.
     * 
     * @param customizationKey The customization key (e.g., "techcorp-v2")
     * @return SessionCustomizations or null if not found
     */
    public SessionCustomizations fetchSessionCustomizations(String customizationKey) {
        try {
            String url = properties.getServiceUrl() + "/api/v1/session/customizations/" + customizationKey;

            log.debug("Fetching customizations from: {}", url);

            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return parseSessionCustomizations(response.getBody(), customizationKey);
            }

            log.warn("No customizations found for key: {}", customizationKey);
            return null;

        } catch (Exception e) {
            log.error("Failed to fetch customizations for key: {}", customizationKey, e);
            return null;
        }
    }

    /**
     * Fetch effective configuration value for a tenant.
     * 
     * @param tenantId  The tenant ID
     * @param configKey The configuration key
     * @return Configuration value or null
     */
    public String fetchConfiguration(String tenantId, String configKey) {
        try {
            String url = properties.getServiceUrl() + "/api/configurations/effective/" + configKey;

            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Tenant-ID", tenantId);

            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    url, HttpMethod.GET, entity, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Object value = response.getBody().get("value");
                return value != null ? value.toString() : null;
            }

            return null;

        } catch (Exception e) {
            log.warn("Failed to fetch config {} for tenant {}: {}", configKey, tenantId, e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private SessionCustomizations parseSessionCustomizations(Map<String, Object> responseBody,
            String customizationKey) {
        try {
            String tenantId = (String) responseBody.get("tenantId");
            String tenantName = (String) responseBody.get("tenantName");
            List<Map<String, Object>> bindingsRaw = (List<Map<String, Object>>) responseBody.get("bindings");

            List<BindingInfo> bindings = bindingsRaw.stream()
                    .map(this::parseBindingInfo)
                    .toList();

            // Build lookup map
            Map<String, BindingInfo> bindingMap = new HashMap<>();
            for (BindingInfo binding : bindings) {
                if (binding.isActive()) {
                    bindingMap.put(binding.getExtensionPointKey(), binding);
                }
            }

            return SessionCustomizations.builder()
                    .customizationKey(customizationKey)
                    .tenantId(tenantId)
                    .tenantName(tenantName)
                    .bindings(bindings)
                    .bindingMap(bindingMap)
                    .build();

        } catch (Exception e) {
            log.error("Failed to parse session customizations", e);
            return null;
        }
    }

    private BindingInfo parseBindingInfo(Map<String, Object> raw) {
        return BindingInfo.builder()
                .extensionPointKey((String) raw.get("extensionPointKey"))
                .customizationId((String) raw.get("customizationId"))
                .serviceEndpoint((String) raw.get("serviceEndpoint"))
                .executionMode((String) raw.get("executionMode"))
                .fallbackPolicy((String) raw.get("fallbackPolicy"))
                .timeoutMs(raw.get("timeoutMs") != null ? ((Number) raw.get("timeoutMs")).intValue() : null)
                .priority(raw.get("priority") != null ? ((Number) raw.get("priority")).intValue() : 0)
                .active(raw.get("active") != null ? (Boolean) raw.get("active") : true)
                .build();
    }
}
package com.sanrats.tabepm.sdk.invoker;

import com.sanrats.common.multitenancy.TenantContext;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.exception.CustomizationException;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.CustomizationRequest;
import com.sanrats.tabepm.sdk.model.CustomizationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Invokes customization services via HTTP.
 */
@Component
public class CustomizationInvoker {

    private static final Logger log = LoggerFactory.getLogger(CustomizationInvoker.class);

    private final RestTemplate restTemplate;
    private final ExtensionPointSdkProperties properties;

    public CustomizationInvoker(RestTemplate restTemplate, ExtensionPointSdkProperties properties) {
        this.restTemplate = restTemplate;
        this.properties = properties;
    }

    /**
     * Invoke a customization service.
     * 
     * @param binding         The binding info with service endpoint
     * @param payload         The method arguments to pass
     * @param previousResults Results from previous execution (for AFTER mode)
     * @return CustomizationResponse
     */
    public CustomizationResponse invoke(BindingInfo binding, Object payload, Object previousResults) {
        String endpoint = binding.getServiceEndpoint();

        log.debug("Invoking customization {} at endpoint: {}",
                binding.getCustomizationId(), endpoint);

        try {
            // Build request
            CustomizationRequest request = CustomizationRequest.builder()
                    .extensionPointKey(binding.getExtensionPointKey())
                    .tenantId(TenantContext.getTenantId())
                    .customizationKey(TenantContext.getCustomizationKey())
                    .userId(TenantContext.getUserId())
                    .requestId(TenantContext.getRequestId())
                    .payload(payload)
                    .previousResults(previousResults)
                    .build();

            // Set headers
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Tenant-ID", TenantContext.getTenantId());
            headers.set("X-Customization-Key", TenantContext.getCustomizationKey());
            if (TenantContext.getRequestId() != null) {
                headers.set("X-Request-ID", TenantContext.getRequestId());
            }

            HttpEntity<CustomizationRequest> entity = new HttpEntity<>(request, headers);

            // Make call
            ResponseEntity<Map> response = restTemplate.postForEntity(endpoint, entity, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return parseResponse(response.getBody());
            }

            return CustomizationResponse.failure("Non-successful response: " + response.getStatusCode());

        } catch (Exception e) {
            log.error("Failed to invoke customization {} at {}: {}",
                    binding.getCustomizationId(), endpoint, e.getMessage());
            throw new CustomizationException(
                    binding.getCustomizationId(),
                    endpoint,
                    "Customization call failed: " + e.getMessage(),
                    e);
        }
    }

    @SuppressWarnings("unchecked")
    private CustomizationResponse parseResponse(Map<String, Object> body) {
        return CustomizationResponse.builder()
                .success(body.get("success") != null ? (Boolean) body.get("success") : true)
                .result(body.get("result"))
                .errorMessage((String) body.get("errorMessage"))
                .errorCode((String) body.get("errorCode"))
                .skipDefault(body.get("skipDefault") != null ? (Boolean) body.get("skipDefault") : false)
                .metadata((Map<String, Object>) body.get("metadata"))
                .build();
    }
}
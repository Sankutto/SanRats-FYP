package com.sanrats.tabepm.sdk.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.exception.ExtensionPointException;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Client for communicating with TABEPM Service.
 * 
 * <p>Fetches session customizations (bindings) for a given customization key.</p>
 */
@Slf4j
@Component
public class TabepmClient {
    
    private final WebClient webClient;
    private final ExtensionPointSdkProperties properties;
    private final ObjectMapper objectMapper;
    
    public TabepmClient(ExtensionPointSdkProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        
        this.webClient = WebClient.builder()
                .baseUrl(properties.getServiceUrl())
                .build();
        
        log.info("TabepmClient initialized: serviceUrl={}", properties.getServiceUrl());
    }
    
    /**
     * Fetch all session customizations for a customization key.
     * 
     * <p>Calls: GET /api/v1/session/customizations/{customizationKey}</p>
     * 
     * @param customizationKey the customization key
     * @return SessionCustomizations containing all bindings
     * @throws ExtensionPointException if the call fails
     */
    public SessionCustomizations getSessionCustomizations(String customizationKey) {
        log.debug("Fetching session customizations for key: {}", customizationKey);
        
        try {
            String response = webClient.get()
                    .uri("/api/v1/session/customizations/{key}", customizationKey)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, clientResponse -> 
                        clientResponse.bodyToMono(String.class)
                            .flatMap(body -> Mono.error(new ExtensionPointException(
                                "TABEPM service error: " + body))))
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(properties.getTimeoutMs()))
                    .block();
            
            return parseSessionCustomizations(response);
            
        } catch (WebClientResponseException e) {
            log.error("TABEPM service returned error for key {}: {} - {}", 
                    customizationKey, e.getStatusCode(), e.getResponseBodyAsString());
            throw new ExtensionPointException(
                    "Failed to fetch customizations: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Failed to fetch session customizations for key {}: {}", 
                    customizationKey, e.getMessage());
            throw new ExtensionPointException(
                    "Failed to fetch customizations: " + e.getMessage(), e);
        }
    }
    
    /**
     * Validate a customization key.
     * 
     * <p>Calls: GET /api/v1/session/validate/{customizationKey}</p>
     * 
     * @param customizationKey the customization key
     * @return true if valid and active
     */
    public boolean validateCustomizationKey(String customizationKey) {
        try {
            String response = webClient.get()
                    .uri("/api/v1/session/validate/{key}", customizationKey)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(properties.getTimeoutMs()))
                    .block();
            
            JsonNode root = objectMapper.readTree(response);
            JsonNode data = root.path("data");
            return data.path("valid").asBoolean(false);
            
        } catch (Exception e) {
            log.warn("Failed to validate customization key {}: {}", 
                    customizationKey, e.getMessage());
            return false;
        }
    }
    
    /**
     * Parse the TABEPM response into SessionCustomizations.
     */
    private SessionCustomizations parseSessionCustomizations(String response) {
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode data = root.path("data");
            
            if (data.isMissingNode()) {
                throw new ExtensionPointException("Invalid TABEPM response: missing data");
            }
            
            List<BindingInfo> bindings = new ArrayList<>();
            JsonNode bindingsNode = data.path("bindings");
            
            if (bindingsNode.isArray()) {
                for (JsonNode bindingNode : bindingsNode) {
                    BindingInfo binding = BindingInfo.builder()
                            .extensionPointKey(bindingNode.path("extensionPointKey").asText())
                            .executionMode(bindingNode.path("executionMode").asText())
                            .customizationId(bindingNode.path("customizationId").asText())
                            .customizationName(bindingNode.path("customizationName").asText())
                            .customizationEndpoint(bindingNode.path("customizationEndpoint").asText())
                            .timeoutMs(bindingNode.path("timeoutMs").asInt(5000))
                            .retryCount(bindingNode.path("retryCount").asInt(1))
                            .fallbackPolicy(bindingNode.path("fallbackPolicy").asText("USE_DEFAULT"))
                            .priority(bindingNode.path("priority").asInt(1))
                            .healthy(bindingNode.path("healthy").asBoolean(true))
                            .build();
                    bindings.add(binding);
                }
            }
            
            SessionCustomizations session = SessionCustomizations.builder()
                    .tenantId(data.path("tenantId").asText())
                    .tenantName(data.path("tenantName").asText())
                    .customizationKey(data.path("customizationKey").asText())
                    .bindings(bindings)
                    .bindingCount(bindings.size())
                    .cachedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(properties.getCache().getTtlMinutes()))
                    .build();
            
            session.buildBindingMap();
            
            log.debug("Parsed {} bindings for customization key: {}", 
                    bindings.size(), session.getCustomizationKey());
            
            return session;
            
        } catch (Exception e) {
            log.error("Failed to parse TABEPM response: {}", e.getMessage());
            throw new ExtensionPointException("Failed to parse TABEPM response: " + e.getMessage(), e);
        }
    }
    
    /**
     * Health check for TABEPM service.
     * 
     * @return true if TABEPM service is healthy
     */
    public boolean isHealthy() {
        try {
            webClient.get()
                    .uri("/api/v1/health")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(5))
                    .block();
            return true;
        } catch (Exception e) {
            log.warn("TABEPM health check failed: {}", e.getMessage());
            return false;
        }
    }
}

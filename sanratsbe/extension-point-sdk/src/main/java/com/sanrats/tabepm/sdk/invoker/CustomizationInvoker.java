package com.sanrats.tabepm.sdk.invoker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.context.ExtensionContext;
import com.sanrats.tabepm.sdk.exception.CustomizationException;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.CustomizationRequest;
import com.sanrats.tabepm.sdk.model.CustomizationResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Invokes customization services with circuit breaker protection.
 * 
 * <p>Each customization service has its own circuit breaker to prevent
 * cascading failures when a service is down.</p>
 */
@Slf4j
@Component
public class CustomizationInvoker {
    
    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final ExtensionPointSdkProperties properties;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final ConcurrentMap<String, CircuitBreaker> circuitBreakers;
    
    public CustomizationInvoker(ObjectMapper objectMapper, 
                                 ExtensionPointSdkProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.circuitBreakers = new ConcurrentHashMap<>();
        
        this.webClient = WebClient.builder().build();
        
        // Configure circuit breaker registry
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(properties.getCircuitBreaker().getFailureRateThreshold())
                .waitDurationInOpenState(Duration.ofMillis(properties.getCircuitBreaker().getWaitDurationMs()))
                .permittedNumberOfCallsInHalfOpenState(properties.getCircuitBreaker().getPermittedNumberOfCallsInHalfOpenState())
                .minimumNumberOfCalls(properties.getCircuitBreaker().getMinimumNumberOfCalls())
                .build();
        
        this.circuitBreakerRegistry = CircuitBreakerRegistry.of(config);
        
        log.info("CustomizationInvoker initialized with circuit breaker: enabled={}", 
                properties.getCircuitBreaker().isEnabled());
    }
    
    /**
     * Invoke a customization service.
     * 
     * @param binding the binding containing service endpoint info
     * @param context the extension context
     * @return the customization response
     * @throws CustomizationException if the call fails
     */
    public CustomizationResponse invoke(BindingInfo binding, ExtensionContext context) {
        String endpoint = binding.getCustomizationEndpoint();
        int timeout = binding.getTimeoutMs() != null ? binding.getTimeoutMs() : properties.getTimeoutMs();
        
        log.debug("Invoking customization: {} at {}", binding.getCustomizationId(), endpoint);
        
        // Get or create circuit breaker for this customization
        CircuitBreaker circuitBreaker = getCircuitBreaker(binding.getCustomizationId());
        
        try {
            // If circuit breaker is enabled, use it
            if (properties.getCircuitBreaker().isEnabled()) {
                return circuitBreaker.executeSupplier(() -> doInvoke(binding, context, endpoint, timeout));
            } else {
                return doInvoke(binding, context, endpoint, timeout);
            }
            
        } catch (io.github.resilience4j.circuitbreaker.CallNotPermittedException e) {
            log.warn("Circuit breaker OPEN for customization: {}", binding.getCustomizationId());
            throw new CustomizationException(
                    "Circuit breaker open for customization: " + binding.getCustomizationId(),
                    context.getExtensionPointKey(),
                    binding.getCustomizationId(),
                    endpoint);
        }
    }
    
    /**
     * Perform the actual HTTP call to the customization service.
     */
    private CustomizationResponse doInvoke(BindingInfo binding, ExtensionContext context, 
                                            String endpoint, int timeout) {
        try {
            CustomizationRequest request = CustomizationRequest.fromContext(context);
            String requestBody = objectMapper.writeValueAsString(request);
            
            log.debug("Sending request to {}: {}", endpoint, requestBody);
            
            String response = webClient.post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, clientResponse ->
                        clientResponse.bodyToMono(String.class)
                            .flatMap(body -> Mono.error(new CustomizationException(
                                    "Customization error: " + body,
                                    context.getExtensionPointKey(),
                                    binding.getCustomizationId(),
                                    endpoint,
                                    clientResponse.statusCode().value()))))
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(timeout))
                    .block();
            
            return parseResponse(response, binding, context);
            
        } catch (WebClientResponseException e) {
            log.error("Customization {} returned error: {} - {}", 
                    binding.getCustomizationId(), e.getStatusCode(), e.getResponseBodyAsString());
            throw new CustomizationException(
                    "Customization HTTP error: " + e.getMessage(),
                    context.getExtensionPointKey(),
                    binding.getCustomizationId(),
                    endpoint,
                    e.getStatusCode().value());
            
        } catch (CustomizationException e) {
            throw e;
            
        } catch (Exception e) {
            log.error("Failed to invoke customization {}: {}", 
                    binding.getCustomizationId(), e.getMessage());
            throw new CustomizationException(
                    "Failed to invoke customization: " + e.getMessage(),
                    context.getExtensionPointKey(),
                    binding.getCustomizationId(),
                    endpoint,
                    e);
        }
    }
    
    /**
     * Parse the customization service response.
     */
    private CustomizationResponse parseResponse(String response, BindingInfo binding, 
                                                  ExtensionContext context) {
        try {
            JsonNode root = objectMapper.readTree(response);
            
            boolean success = root.path("success").asBoolean(false);
            
            if (!success) {
                String error = root.path("error").asText("Unknown error");
                String errorCode = root.path("errorCode").asText(null);
                log.warn("Customization {} returned error: {}", binding.getCustomizationId(), error);
                return CustomizationResponse.error(error, errorCode);
            }
            
            // Parse the result - keep it as JsonNode for flexibility
            JsonNode resultNode = root.path("result");
            Object result = objectMapper.treeToValue(resultNode, Object.class);
            
            log.debug("Customization {} completed successfully", binding.getCustomizationId());
            
            return CustomizationResponse.success(result);
            
        } catch (Exception e) {
            log.error("Failed to parse customization response: {}", e.getMessage());
            throw new CustomizationException(
                    "Failed to parse customization response: " + e.getMessage(),
                    context.getExtensionPointKey(),
                    binding.getCustomizationId(),
                    binding.getCustomizationEndpoint(),
                    e);
        }
    }
    
    /**
     * Get or create a circuit breaker for a customization.
     */
    private CircuitBreaker getCircuitBreaker(String customizationId) {
        return circuitBreakers.computeIfAbsent(customizationId, 
                id -> circuitBreakerRegistry.circuitBreaker("customization-" + id));
    }
    
    /**
     * Get circuit breaker state for a customization.
     * 
     * @param customizationId the customization ID
     * @return circuit breaker state (CLOSED, OPEN, HALF_OPEN)
     */
    public String getCircuitBreakerState(String customizationId) {
        CircuitBreaker cb = circuitBreakers.get(customizationId);
        return cb != null ? cb.getState().name() : "NOT_INITIALIZED";
    }
    
    /**
     * Reset circuit breaker for a customization.
     * 
     * @param customizationId the customization ID
     */
    public void resetCircuitBreaker(String customizationId) {
        CircuitBreaker cb = circuitBreakers.get(customizationId);
        if (cb != null) {
            cb.reset();
            log.info("Reset circuit breaker for customization: {}", customizationId);
        }
    }
    
    /**
     * Check if circuit breaker is allowing calls for a customization.
     * 
     * @param customizationId the customization ID
     * @return true if calls are allowed
     */
    public boolean isCircuitBreakerClosed(String customizationId) {
        CircuitBreaker cb = circuitBreakers.get(customizationId);
        return cb == null || cb.getState() == CircuitBreaker.State.CLOSED 
                || cb.getState() == CircuitBreaker.State.HALF_OPEN;
    }
}

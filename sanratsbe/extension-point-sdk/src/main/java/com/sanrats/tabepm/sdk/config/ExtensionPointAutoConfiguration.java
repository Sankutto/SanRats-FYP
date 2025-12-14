package com.sanrats.tabepm.sdk.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sanrats.tabepm.sdk.aspect.ExtensionPointAspect;
import com.sanrats.tabepm.sdk.cache.BindingCache;
import com.sanrats.tabepm.sdk.client.TabepmClient;
import com.sanrats.tabepm.sdk.context.RequestContextHolder;
import com.sanrats.tabepm.sdk.invoker.CustomizationInvoker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * Auto-configuration for the TABEPM Extension Point SDK.
 * 
 * <p>Automatically configures all SDK components when the SDK is on the classpath.</p>
 * 
 * <p>Can be disabled with: {@code tabepm.sdk.enabled=false}</p>
 * 
 * <h2>Configured Components:</h2>
 * <ul>
 *   <li>{@link ExtensionPointSdkProperties} - Configuration properties</li>
 *   <li>{@link RequestContextHolder} - HTTP request context access</li>
 *   <li>{@link BindingCache} - Local binding cache</li>
 *   <li>{@link TabepmClient} - TABEPM service client</li>
 *   <li>{@link CustomizationInvoker} - Customization service invoker</li>
 *   <li>{@link ExtensionPointAspect} - AOP aspect for @ExtensionPoint</li>
 * </ul>
 */
@AutoConfiguration
@EnableConfigurationProperties(ExtensionPointSdkProperties.class)
@EnableAspectJAutoProxy
@ConditionalOnProperty(prefix = "tabepm.sdk", name = "enabled", havingValue = "true", matchIfMissing = true)
@Slf4j
public class ExtensionPointAutoConfiguration {
    
    /**
     * Create ObjectMapper with Java 8 time support.
     */
    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper extensionPointObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }
    
    /**
     * Create RequestContextHolder for accessing HTTP request context.
     */
    @Bean
    @ConditionalOnMissingBean
    public RequestContextHolder requestContextHolder() {
        log.debug("Creating RequestContextHolder");
        return new RequestContextHolder();
    }
    
    /**
     * Create BindingCache for caching session customizations.
     */
    @Bean
    @ConditionalOnMissingBean
    public BindingCache bindingCache(ExtensionPointSdkProperties properties) {
        log.debug("Creating BindingCache with TTL={}min, maxSize={}", 
                properties.getCache().getTtlMinutes(),
                properties.getCache().getMaxSize());
        return new BindingCache(properties);
    }
    
    /**
     * Create TabepmClient for fetching bindings from TABEPM service.
     */
    @Bean
    @ConditionalOnMissingBean
    public TabepmClient tabepmClient(ExtensionPointSdkProperties properties, 
                                      ObjectMapper objectMapper) {
        log.debug("Creating TabepmClient with serviceUrl={}", properties.getServiceUrl());
        return new TabepmClient(properties, objectMapper);
    }
    
    /**
     * Create CustomizationInvoker for calling customization services.
     */
    @Bean
    @ConditionalOnMissingBean
    public CustomizationInvoker customizationInvoker(ObjectMapper objectMapper,
                                                      ExtensionPointSdkProperties properties) {
        log.debug("Creating CustomizationInvoker with circuit breaker enabled={}", 
                properties.getCircuitBreaker().isEnabled());
        return new CustomizationInvoker(objectMapper, properties);
    }
    
    /**
     * Create ExtensionPointAspect for intercepting @ExtensionPoint methods.
     */
    @Bean
    @ConditionalOnMissingBean
    public ExtensionPointAspect extensionPointAspect(ExtensionPointSdkProperties properties,
                                                      RequestContextHolder requestContextHolder,
                                                      BindingCache bindingCache,
                                                      TabepmClient tabepmClient,
                                                      CustomizationInvoker customizationInvoker,
                                                      ObjectMapper objectMapper) {
        log.info("Creating ExtensionPointAspect - SDK is ENABLED");
        return new ExtensionPointAspect(properties, requestContextHolder, bindingCache,
                tabepmClient, customizationInvoker, objectMapper);
    }
}

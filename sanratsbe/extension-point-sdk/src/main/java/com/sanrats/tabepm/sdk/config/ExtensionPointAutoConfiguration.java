package com.sanrats.tabepm.sdk.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sanrats.tabepm.sdk.aspect.ExtensionPointAspect;
import com.sanrats.tabepm.sdk.cache.BindingCache;
import com.sanrats.tabepm.sdk.client.TabepmClient;
import com.sanrats.tabepm.sdk.invoker.CustomizationInvoker;
import com.sanrats.tabepm.sdk.service.TenantConfigurationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Auto-configuration for Extension Point SDK.
 * 
 * Enabled by default when tabepm.sdk.enabled=true (default)
 */
@Configuration
@EnableAspectJAutoProxy
@EnableConfigurationProperties(ExtensionPointSdkProperties.class)
@ConditionalOnProperty(name = "tabepm.sdk.enabled", havingValue = "true", matchIfMissing = true)
public class ExtensionPointAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public RestTemplate sdkRestTemplate(RestTemplateBuilder builder, ExtensionPointSdkProperties properties) {
        return builder
                .setConnectTimeout(Duration.ofMillis(properties.getTimeoutMs()))
                .setReadTimeout(Duration.ofMillis(properties.getTimeoutMs()))
                .build();
    }

    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper sdkObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    @Bean
    @ConditionalOnMissingBean
    public BindingCache bindingCache(ExtensionPointSdkProperties properties) {
        return new BindingCache(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public TabepmClient tabepmClient(RestTemplate sdkRestTemplate,
            ObjectMapper sdkObjectMapper,
            ExtensionPointSdkProperties properties) {
        return new TabepmClient(sdkRestTemplate, sdkObjectMapper, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public CustomizationInvoker customizationInvoker(RestTemplate sdkRestTemplate,
            ExtensionPointSdkProperties properties) {
        return new CustomizationInvoker(sdkRestTemplate, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public TenantConfigurationService tenantConfigurationService(TabepmClient tabepmClient,
            ObjectMapper sdkObjectMapper,
            ExtensionPointSdkProperties properties) {
        return new TenantConfigurationService(tabepmClient, sdkObjectMapper, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public ExtensionPointAspect extensionPointAspect(ExtensionPointSdkProperties properties,
            BindingCache bindingCache,
            TabepmClient tabepmClient,
            CustomizationInvoker customizationInvoker) {
        return new ExtensionPointAspect(properties, bindingCache, tabepmClient, customizationInvoker);
    }
}
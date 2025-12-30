package com.sanrats.tabepm.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for Redis caching.
 * Defines cache managers and cache configurations for different use cases.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Default cache TTL (time-to-live).
     */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

    /**
     * Resolution cache TTL - shorter since it's performance-critical.
     */
    private static final Duration RESOLUTION_TTL = Duration.ofMinutes(5);

    /**
     * Tenant config cache TTL.
     */
    private static final Duration TENANT_CONFIG_TTL = Duration.ofMinutes(15);

    /**
     * Session customizations cache TTL - longer since it's session-based.
     */
    private static final Duration SESSION_CUSTOMIZATIONS_TTL = Duration.ofHours(24);

    /**
     * Merged configurations cache TTL.
     */
    private static final Duration MERGED_CONFIG_TTL = Duration.ofMinutes(15);

    /**
     * Configure Redis cache manager with different TTLs for different caches.
     */
    @Bean
    @Primary
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        // Default cache configuration
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DEFAULT_TTL)
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer()))
                .disableCachingNullValues();

        // Cache-specific configurations
        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();

        // =====================================================
        // Resolution & Runtime Caches
        // =====================================================

        // Resolution cache - short TTL for quick updates (used by ResolutionService)
        cacheConfigurations.put("resolutions", defaultConfig.entryTtl(RESOLUTION_TTL));

        // =====================================================
        // Tenant Configuration Caches
        // =====================================================

        // Tenant configurations cache (used by TenantConfigService)
        cacheConfigurations.put("tenantConfigs", defaultConfig.entryTtl(TENANT_CONFIG_TTL));

        // Merged configurations cache (used by
        // ConfigurationService.getMergedConfiguration)
        cacheConfigurations.put("tenantMergedConfigs", defaultConfig.entryTtl(MERGED_CONFIG_TTL));

        // Simplified configurations cache (used by
        // ConfigurationService.getSimplifiedConfiguration)
        cacheConfigurations.put("tenantSimpleConfigs", defaultConfig.entryTtl(MERGED_CONFIG_TTL));

        // =====================================================
        // Session & Health Caches
        // =====================================================

        // Session customizations cache - longer TTL for session-based data
        cacheConfigurations.put("sessionCustomizations", defaultConfig.entryTtl(SESSION_CUSTOMIZATIONS_TTL));

        // Health status cache - very short TTL for real-time health monitoring
        cacheConfigurations.put("healthStatus", defaultConfig.entryTtl(Duration.ofSeconds(30)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .transactionAware()
                .build();
    }

    /**
     * Configure RedisTemplate for manual Redis operations.
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // Use String serializer for keys
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());

        // Use JSON serializer for values
        GenericJackson2JsonRedisSerializer jsonSerializer = new GenericJackson2JsonRedisSerializer();
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * String-only RedisTemplate for simple string operations.
     */
    @Bean
    public RedisTemplate<String, String> stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }
}
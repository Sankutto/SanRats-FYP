package com.sanrats.tabepm.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Event publisher for publishing tenant events to Redis.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantEventPublisher {

    private static final String TENANT_EVENTS_CHANNEL = "sanrats:tenant:events";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Publish a tenant event to Redis.
     */
    public void publishEvent(TenantEvent event) {
        try {
            // Configure ObjectMapper with JavaTimeModule if not already configured
            if (!objectMapper.getRegisteredModuleIds().contains(new JavaTimeModule().getTypeId())) {
                objectMapper.registerModule(new JavaTimeModule());
            }

            String eventJson = objectMapper.writeValueAsString(event);
            
            log.info("Publishing tenant event: type={}, tenant_id={}, customization_key={}",
                    event.getEventType(), event.getTenantId(), event.getCustomizationKey());
            
            redisTemplate.convertAndSend(TENANT_EVENTS_CHANNEL, eventJson);
            
            log.debug("Successfully published tenant event: {}", eventJson);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize tenant event: {}", event, e);
            throw new RuntimeException("Failed to publish tenant event", e);
        } catch (Exception e) {
            log.error("Failed to publish tenant event to Redis: {}", event, e);
            throw new RuntimeException("Failed to publish tenant event", e);
        }
    }

    /**
     * Publish tenant created event.
     */
    public void publishTenantCreated(String tenantId, String tenantName, String customizationKey,
                                     String status, String tier, String industry,
                                     java.util.Map<String, Object> config, String performedBy) {
        TenantEvent event = TenantEvent.builder()
                .eventType(TenantEvent.EventType.TENANT_CREATED)
                .tenantId(tenantId)
                .tenantName(tenantName)
                .customizationKey(customizationKey)
                .status(status)
                .tier(tier)
                .industry(industry)
                .config(config)
                .timestamp(java.time.LocalDateTime.now())
                .performedBy(performedBy)
                .build();
        
        publishEvent(event);
    }

    /**
     * Publish tenant updated event.
     */
    public void publishTenantUpdated(String tenantId, String tenantName, String customizationKey,
                                     String status, String tier, String industry,
                                     java.util.Map<String, Object> config, String performedBy) {
        TenantEvent event = TenantEvent.builder()
                .eventType(TenantEvent.EventType.TENANT_UPDATED)
                .tenantId(tenantId)
                .tenantName(tenantName)
                .customizationKey(customizationKey)
                .status(status)
                .tier(tier)
                .industry(industry)
                .config(config)
                .timestamp(java.time.LocalDateTime.now())
                .performedBy(performedBy)
                .build();
        
        publishEvent(event);
    }

    /**
     * Publish tenant deleted event.
     */
    public void publishTenantDeleted(String tenantId, String performedBy) {
        TenantEvent event = TenantEvent.builder()
                .eventType(TenantEvent.EventType.TENANT_DELETED)
                .tenantId(tenantId)
                .timestamp(java.time.LocalDateTime.now())
                .performedBy(performedBy)
                .build();
        
        publishEvent(event);
    }
}

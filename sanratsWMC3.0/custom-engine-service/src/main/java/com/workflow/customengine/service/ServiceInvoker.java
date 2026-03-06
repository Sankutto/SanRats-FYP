package com.workflow.customengine.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.ServiceRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.*;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceInvoker {
    
    private final RestTemplate restTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    
    @Retryable(
        retryFor = {Exception.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public Map<String, Object> invoke(ServiceRegistry service, Map<String, Object> request, 
                                     Long timeoutMs, Integer maxRetries) throws Exception {
        
        log.info("🚀 Invoking service: {} ({})", service.getServiceKey(), service.getProtocol());
        
        switch (service.getProtocol()) {
            case REST -> {
                return invokeREST(service, request, timeoutMs);
            }
            case RABBITMQ -> {
                return invokeRabbitMQ(service, request);
            }
            case GRPC -> {
                throw new UnsupportedOperationException("gRPC not implemented yet");
            }
            default -> throw new IllegalArgumentException("Unknown protocol: " + service.getProtocol());
        }
    }
    
    private Map<String, Object> invokeREST(ServiceRegistry service, Map<String, Object> request, 
                                          Long timeoutMs) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
        
        // Set timeout
        restTemplate.getInterceptors().clear();
        
        ResponseEntity<Map> response;
        if ("GET".equalsIgnoreCase(service.getMethod())) {
            response = restTemplate.getForEntity(service.getEndpoint(), Map.class);
        } else {
            response = restTemplate.postForEntity(service.getEndpoint(), entity, Map.class);
        }
        
        if (response.getStatusCode().is2xxSuccessful()) {
            return response.getBody();
        } else {
            throw new RuntimeException("Service returned error: " + response.getStatusCode());
        }
    }
    
    private Map<String, Object> invokeRabbitMQ(ServiceRegistry service, Map<String, Object> request) {
        // For async RabbitMQ, we publish and return immediately
        String routingKey = service.getMetadata().getOrDefault("routingKey", service.getServiceKey());
        String exchange = service.getMetadata().getOrDefault("exchange", "workflow.events");
        
        rabbitTemplate.convertAndSend(exchange, routingKey, request);
        
        // Return acknowledgment
        return Map.of(
            "status", "PUBLISHED",
            "routingKey", routingKey,
            "timestamp", System.currentTimeMillis()
        );
    }
}

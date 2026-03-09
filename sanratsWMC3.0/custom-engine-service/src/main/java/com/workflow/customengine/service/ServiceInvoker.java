package com.workflow.customengine.service;

import com.workflow.customengine.model.ServiceRegistry;
import com.workflow.customengine.trace.TraceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceInvoker {

    private final RestTemplate restTemplate;
    private final OutboxService outboxService;
    private final ServiceCircuitBreaker serviceCircuitBreaker;

    public Map<String, Object> invoke(
            ServiceRegistry service,
            Map<String, Object> request,
            Long timeoutMs,
            Integer maxRetries) throws Exception {

        log.info("Invoking service: {} ({})", service.getServiceKey(), service.getProtocol());

        if (!serviceCircuitBreaker.allowRequest(service.getServiceKey())) {
            throw new IllegalStateException("Circuit open for service: " + service.getServiceKey());
        }

        RetryProfile retryProfile = resolveRetryProfile(service, maxRetries);
        Exception lastException = null;

        for (int attempt = 1; attempt <= retryProfile.maxAttempts; attempt++) {
            try {
                Map<String, Object> response = switch (service.getProtocol()) {
                    case REST -> invokeREST(service, request, timeoutMs);
                    case RABBITMQ -> invokeRabbitMQ(service, request);
                    case GRPC -> throw new UnsupportedOperationException("gRPC not implemented yet");
                    default -> throw new IllegalArgumentException("Unknown protocol: " + service.getProtocol());
                };
                serviceCircuitBreaker.onSuccess(service.getServiceKey());
                return response;
            } catch (Exception e) {
                lastException = e;
                serviceCircuitBreaker.onFailure(service.getServiceKey());
                if (attempt >= retryProfile.maxAttempts) {
                    break;
                }
                long backoffMs = retryProfile.backoffForAttempt(attempt);
                log.warn("Service {} failed on attempt {}/{}. Retrying in {}ms",
                    service.getServiceKey(), attempt, retryProfile.maxAttempts, backoffMs);
                Thread.sleep(backoffMs);
            }
        }

        throw lastException == null ? new IllegalStateException("Service invocation failed") : lastException;
    }

    private Map<String, Object> invokeREST(
            ServiceRegistry service,
            Map<String, Object> request,
            Long timeoutMs) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(TraceContext.TRACE_ID_HEADER, TraceContext.ensureTraceId());

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
        ResponseEntity<Map> response;
        if ("GET".equalsIgnoreCase(service.getMethod())) {
            response = restTemplate.getForEntity(service.getEndpoint(), Map.class);
        } else {
            response = restTemplate.postForEntity(service.getEndpoint(), entity, Map.class);
        }

        if (response.getStatusCode().is2xxSuccessful()) {
            return response.getBody();
        }
        throw new RuntimeException("Service returned error: " + response.getStatusCode());
    }

    private Map<String, Object> invokeRabbitMQ(ServiceRegistry service, Map<String, Object> request) {
        String routingKey = service.getMetadata().getOrDefault("routingKey", service.getServiceKey());
        String exchange = service.getMetadata().getOrDefault("exchange", "workflow.events");

        outboxService.enqueue(
            "INJECTION_SERVICE_EVENT",
            exchange,
            routingKey,
            request,
            Map.of(TraceContext.TRACE_ID_HEADER, TraceContext.ensureTraceId())
        );

        return Map.of(
            "status", "QUEUED",
            "routingKey", routingKey,
            "timestamp", System.currentTimeMillis()
        );
    }

    private RetryProfile resolveRetryProfile(ServiceRegistry service, Integer maxRetriesFromPolicy) {
        int configuredRetries = parseInt(service.getMetadata().get("retry.maxRetries"), 0);
        int policyRetries = maxRetriesFromPolicy == null ? 0 : Math.max(maxRetriesFromPolicy, 0);
        int retries = Math.max(configuredRetries, policyRetries);

        long initialDelay = parseLong(service.getMetadata().get("retry.initialDelayMs"), 250L);
        double multiplier = parseDouble(service.getMetadata().get("retry.multiplier"), 2.0d);
        long maxDelay = parseLong(service.getMetadata().get("retry.maxDelayMs"), 5000L);
        return new RetryProfile(retries + 1, initialDelay, multiplier, maxDelay);
    }

    private int parseInt(String value, int defaultValue) {
        try {
            return value == null ? defaultValue : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private long parseLong(String value, long defaultValue) {
        try {
            return value == null ? defaultValue : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private double parseDouble(String value, double defaultValue) {
        try {
            return value == null ? defaultValue : Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private record RetryProfile(int maxAttempts, long initialDelayMs, double multiplier, long maxDelayMs) {
        private long backoffForAttempt(int attempt) {
            double value = initialDelayMs * Math.pow(multiplier, Math.max(attempt - 1, 0));
            return Math.min((long) value, maxDelayMs);
        }
    }
}

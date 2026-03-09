package com.workflow.customengine.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class ServiceCircuitBreaker {

    private final ConcurrentMap<String, BreakerState> states = new ConcurrentHashMap<>();

    @Value("${wmc.resilience.circuit.failure-threshold:5}")
    private int failureThreshold;

    @Value("${wmc.resilience.circuit.open-ms:30000}")
    private long openDurationMs;

    public boolean allowRequest(String serviceKey) {
        BreakerState state = states.get(serviceKey);
        if (state == null || !state.open) {
            return true;
        }
        if (Instant.now().isAfter(state.openUntil)) {
            state.open = false;
            state.consecutiveFailures = 0;
            return true;
        }
        return false;
    }

    public void onSuccess(String serviceKey) {
        states.remove(serviceKey);
    }

    public void onFailure(String serviceKey) {
        BreakerState state = states.computeIfAbsent(serviceKey, k -> new BreakerState());
        state.consecutiveFailures++;
        if (state.consecutiveFailures >= failureThreshold) {
            state.open = true;
            state.openUntil = Instant.now().plusMillis(openDurationMs);
        }
    }

    private static class BreakerState {
        int consecutiveFailures = 0;
        boolean open = false;
        Instant openUntil = Instant.EPOCH;
    }
}

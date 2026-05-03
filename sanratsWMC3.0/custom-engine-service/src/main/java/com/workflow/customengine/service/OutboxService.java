package com.workflow.customengine.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.OutboxEvent;
import com.workflow.customengine.repository.OutboxEventRepository;
import com.workflow.customengine.trace.TraceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public OutboxEvent enqueue(
            String eventType,
            String exchangeName,
            String routingKey,
            Map<String, Object> payload,
            Map<String, Object> headers) {
        OutboxEvent event = new OutboxEvent();
        event.setEventType(eventType);
        event.setExchangeName(exchangeName);
        event.setRoutingKey(routingKey);
        event.setPayloadJson(toJson(payload));

        Map<String, Object> effectiveHeaders = new HashMap<>();
        if (headers != null) {
            effectiveHeaders.putAll(headers);
        }
        effectiveHeaders.putIfAbsent(TraceContext.TRACE_ID_HEADER, TraceContext.ensureTraceId());
        event.setHeadersJson(toJson(effectiveHeaders));

        event.setStatus(OutboxEvent.OutboxStatus.PENDING);
        event.setAttempts(0);
        event.setNextAttemptAt(Instant.now());
        OutboxEvent saved = outboxEventRepository.save(event);
        log.debug("Outbox event queued: id={}, type={}, routingKey={}", saved.getId(), eventType, routingKey);
        return saved;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to serialize outbox payload", e);
        }
    }
}

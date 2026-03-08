package com.workflow.customengine.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.OutboxEvent;
import com.workflow.customengine.repository.OutboxEventRepository;
import com.workflow.customengine.trace.TraceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Value("${wmc.outbox.batch-size:50}")
    private int batchSize;

    @Value("${wmc.outbox.max-attempts:8}")
    private int maxAttempts;

    @Value("${wmc.outbox.base-backoff-ms:500}")
    private long baseBackoffMs;

    @Scheduled(fixedDelayString = "${wmc.outbox.publish-interval-ms:1000}")
    public void publishPendingEvents() {
        List<OutboxEvent> batch = outboxEventRepository.findByStatusAndNextAttemptAtBeforeOrderByCreatedAtAsc(
            OutboxEvent.OutboxStatus.PENDING,
            Instant.now(),
            PageRequest.of(0, Math.max(batchSize, 1))
        );

        for (OutboxEvent event : batch) {
            publishSingle(event);
        }
    }

    @Transactional
    protected void publishSingle(OutboxEvent event) {
        Map<String, Object> payload = parseJson(event.getPayloadJson());
        Map<String, Object> headers = parseJson(event.getHeadersJson());
        String traceId = String.valueOf(headers.getOrDefault(TraceContext.TRACE_ID_HEADER, ""));

        try {
            if (!traceId.isBlank()) {
                TraceContext.setTraceId(traceId);
            }
            rabbitTemplate.convertAndSend(
                event.getExchangeName(),
                event.getRoutingKey(),
                payload,
                message -> {
                    headers.forEach((k, v) -> message.getMessageProperties().setHeader(k, v));
                    return message;
                }
            );

            event.setStatus(OutboxEvent.OutboxStatus.PUBLISHED);
            event.setPublishedAt(Instant.now());
            event.setLastError(null);
            outboxEventRepository.save(event);
        } catch (Exception e) {
            int attempts = event.getAttempts() + 1;
            event.setAttempts(attempts);
            event.setLastError(e.getMessage());
            if (attempts >= maxAttempts) {
                event.setStatus(OutboxEvent.OutboxStatus.DEAD);
                log.error("Outbox event moved to DEAD state: id={}, error={}", event.getId(), e.getMessage());
            } else {
                long backoff = (long) (baseBackoffMs * Math.pow(2, attempts - 1));
                event.setNextAttemptAt(Instant.now().plusMillis(backoff));
                log.warn("Outbox publish failed. id={}, attempts={}, nextAttemptAt={}",
                    event.getId(), attempts, event.getNextAttemptAt());
            }
            outboxEventRepository.save(event);
        } finally {
            TraceContext.clear();
        }
    }

    private Map<String, Object> parseJson(String value) {
        if (value == null || value.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(value, new TypeReference<>() {
            });
        } catch (Exception e) {
            log.error("Failed to parse outbox json payload", e);
            return Collections.emptyMap();
        }
    }
}

package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(
    name = "outbox_events",
    indexes = {
        @Index(name = "idx_outbox_status_next_attempt", columnList = "status, nextAttemptAt"),
        @Index(name = "idx_outbox_created_at", columnList = "createdAt")
    }
)
@Data
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String exchangeName;

    @Column(nullable = false)
    private String routingKey;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payloadJson;

    @Column(columnDefinition = "TEXT")
    private String headersJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxStatus status = OutboxStatus.PENDING;

    @Column(nullable = false)
    private Integer attempts = 0;

    @Column(nullable = false)
    private Instant nextAttemptAt = Instant.now();

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant publishedAt;

    @Column(columnDefinition = "TEXT")
    private String lastError;

    public enum OutboxStatus {
        PENDING,
        PUBLISHED,
        DEAD
    }
}

package com.workflow.customengine.repository;

import com.workflow.customengine.model.OutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {

    List<OutboxEvent> findByStatusAndNextAttemptAtBeforeOrderByCreatedAtAsc(
        OutboxEvent.OutboxStatus status,
        Instant nextAttemptAt,
        Pageable pageable
    );
}

package com.example.shop.common.messaging;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Idempotent-consumer pattern. Records the event id in the same transaction as the
 * business change, so "processed" and "applied" can never disagree.
 *
 * If two threads race on the same event, the primary key on processed_event makes
 * one transaction fail and roll back; the Kafka error handler retries it and the
 * retry sees the event as already processed.
 */
@Component
public class IdempotencyGuard {

    private final ProcessedEventRepository repository;

    public IdempotencyGuard(ProcessedEventRepository repository) {
        this.repository = repository;
    }

    /**
     * @return true the first time an event id is seen, false for duplicates
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(UUID eventId) {
        if (repository.existsById(eventId)) {
            return false;
        }
        repository.save(new ProcessedEvent(eventId, Instant.now()));
        return true;
    }
}

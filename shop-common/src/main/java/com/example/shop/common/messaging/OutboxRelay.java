package com.example.shop.common.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Polls the outbox table and publishes pending rows to Kafka.
 *
 * Delivery guarantee: AT-LEAST-ONCE. If the process dies after Kafka acknowledges a
 * send but before this transaction commits, the row is published again on restart.
 * That is why every consumer goes through {@link IdempotencyGuard}.
 *
 * Alternative worth comparing in an ADR: Change Data Capture (Debezium) tailing the
 * outbox table instead of polling.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository repository;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(OutboxRepository repository, KafkaTemplate<String, String> kafka) {
        this.repository = repository;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${shop.outbox.poll-interval-ms:500}")
    @Transactional
    public void publishPending() {
        for (OutboxEvent event : repository.lockNextBatch()) {
            try {
                kafka.send(event.getTopic(), event.getMessageKey(), event.getPayload()).get(5, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
                log.debug("Published {} {} to {}", event.getEventType(), event.getId(), event.getTopic());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (ExecutionException | TimeoutException e) {
                // Stop at the first failure so events for the same order keep their order.
                log.warn("Kafka publish failed for outbox event {}, will retry: {}", event.getId(), e.getMessage());
                return;
            }
        }
    }
}

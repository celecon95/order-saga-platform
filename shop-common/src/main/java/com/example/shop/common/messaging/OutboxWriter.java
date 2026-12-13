package com.example.shop.common.messaging;

import com.example.shop.common.events.EventEnvelope;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * The only way services publish events. Propagation.MANDATORY makes it fail fast if
 * someone calls it outside a business transaction, which would defeat the outbox.
 */
@Component
public class OutboxWriter {

    private final OutboxRepository repository;
    private final EventCodec codec;

    public OutboxWriter(OutboxRepository repository, EventCodec codec) {
        this.repository = repository;
        this.codec = codec;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String topic, UUID orderId, Object event) {
        EventEnvelope envelope = codec.wrap(orderId, event);
        repository.save(new OutboxEvent(
                envelope.eventId(),
                topic,
                orderId.toString(),
                envelope.eventType(),
                codec.write(envelope),
                envelope.occurredAt()));
    }
}

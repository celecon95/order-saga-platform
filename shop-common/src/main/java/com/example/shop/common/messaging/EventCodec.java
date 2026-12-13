package com.example.shop.common.messaging;

import com.example.shop.common.events.EventEnvelope;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * Converts between event records, envelopes and the JSON strings that go over Kafka.
 * Jackson 3 (package {@code tools.jackson}) is the default in Spring Boot 4 and throws
 * unchecked exceptions, so there is no checked-exception noise here.
 */
@Component
public class EventCodec {

    private final JsonMapper json;

    public EventCodec(JsonMapper json) {
        this.json = json;
    }

    public EventEnvelope wrap(UUID orderId, Object event) {
        return new EventEnvelope(
                UUID.randomUUID(),
                event.getClass().getSimpleName(),
                orderId,
                Instant.now(),
                json.valueToTree(event));
    }

    public String write(EventEnvelope envelope) {
        return json.writeValueAsString(envelope);
    }

    public EventEnvelope read(String message) {
        return json.readValue(message, EventEnvelope.class);
    }

    public <T> T payload(EventEnvelope envelope, Class<T> type) {
        return json.treeToValue(envelope.payload(), type);
    }
}

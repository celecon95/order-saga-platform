package com.example.shop.common.events;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * Wire format for every message on every topic.
 *
 * @param eventId    unique per event; consumers use it for de-duplication (idempotency)
 * @param eventType  simple class name of the payload record, see {@link EventTypes}
 * @param orderId    saga correlation id; also used as the Kafka message key so all
 *                   events for one order land on the same partition (per-topic ordering)
 * @param occurredAt when the producing service committed the change
 * @param payload    the event record serialized as JSON
 */
public record EventEnvelope(UUID eventId, String eventType, UUID orderId, Instant occurredAt, JsonNode payload) {
}

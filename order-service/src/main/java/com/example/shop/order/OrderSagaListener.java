package com.example.shop.order;

import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Thin adapter: parse, then delegate to the transactional service. If the service
 * throws, the offset is not committed and Spring Kafka's DefaultErrorHandler retries.
 *
 * EXERCISE: configure a DeadLetterPublishingRecoverer so poison messages go to
 * "<topic>.DLT" after N attempts instead of only being logged.
 */
@Component
public class OrderSagaListener {

    private final OrderService service;
    private final EventCodec codec;

    public OrderSagaListener(OrderService service, EventCodec codec) {
        this.service = service;
        this.codec = codec;
    }

    @KafkaListener(topics = {Topics.INVENTORY_EVENTS, Topics.PAYMENT_EVENTS})
    public void onMessage(String message) {
        service.on(codec.read(message));
    }
}

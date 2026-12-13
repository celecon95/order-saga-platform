package com.example.shop.inventory;

import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InventoryListener {

    private final InventoryService service;
    private final EventCodec codec;

    public InventoryListener(InventoryService service, EventCodec codec) {
        this.service = service;
        this.codec = codec;
    }

    @KafkaListener(topics = {Topics.ORDER_EVENTS, Topics.PAYMENT_EVENTS})
    public void onMessage(String message) {
        service.on(codec.read(message));
    }
}

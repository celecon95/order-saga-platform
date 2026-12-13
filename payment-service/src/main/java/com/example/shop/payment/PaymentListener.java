package com.example.shop.payment;

import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentListener {

    private final PaymentService service;
    private final EventCodec codec;

    public PaymentListener(PaymentService service, EventCodec codec) {
        this.service = service;
        this.codec = codec;
    }

    @KafkaListener(topics = {Topics.INVENTORY_EVENTS, Topics.ORDER_EVENTS})
    public void onMessage(String message) {
        service.on(codec.read(message));
    }
}

package com.example.shop.payment;

import com.example.shop.common.events.InventoryReserved;
import com.example.shop.common.events.PaymentCompleted;
import com.example.shop.common.events.PaymentFailed;
import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock PaymentRepository payments;
    @Mock OutboxWriter outbox;
    @Mock IdempotencyGuard guard;

    private final EventCodec codec = new EventCodec(JsonMapper.builder().build());
    private PaymentService service;
    private final UUID orderId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, outbox, guard, codec, new BigDecimal("1000"));
    }

    @Test
    void approvesAmountWithinLimit() {
        when(guard.firstTime(any())).thenReturn(true);

        service.on(codec.wrap(orderId, new InventoryReserved(orderId, "C-1", new BigDecimal("999.99"))));

        verify(outbox).append(eq(Topics.PAYMENT_EVENTS), eq(orderId), any(PaymentCompleted.class));
    }

    @Test
    void declinesAmountAboveLimit() {
        when(guard.firstTime(any())).thenReturn(true);

        service.on(codec.wrap(orderId, new InventoryReserved(orderId, "C-1", new BigDecimal("1500.00"))));

        verify(outbox).append(eq(Topics.PAYMENT_EVENTS), eq(orderId), any(PaymentFailed.class));
    }
}

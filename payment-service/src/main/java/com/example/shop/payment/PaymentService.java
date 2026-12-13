package com.example.shop.payment;

import com.example.shop.common.events.EventEnvelope;
import com.example.shop.common.events.EventTypes;
import com.example.shop.common.events.InventoryReserved;
import com.example.shop.common.events.PaymentCompleted;
import com.example.shop.common.events.PaymentFailed;
import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Simulated payment gateway: any amount above the approval limit is declined, which
 * lets you trigger the compensation path on demand.
 *
 * EXERCISE (App 1 + Resilience4j): replace the simulation with an HTTP call to a fake
 * gateway that is sometimes slow or down; add timeout, retry and circuit breaker, and
 * decide what the saga should do when the gateway is unavailable.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final OutboxWriter outbox;
    private final IdempotencyGuard guard;
    private final EventCodec codec;
    private final BigDecimal approvalLimit;

    public PaymentService(PaymentRepository payments, OutboxWriter outbox, IdempotencyGuard guard, EventCodec codec,
                          @Value("${shop.payment.approval-limit:1000}") BigDecimal approvalLimit) {
        this.payments = payments;
        this.outbox = outbox;
        this.guard = guard;
        this.codec = codec;
        this.approvalLimit = approvalLimit;
    }

    /** Saga step 3: charge the customer once stock is reserved. */
    @Transactional
    public void on(EventEnvelope event) {
        if (!EventTypes.INVENTORY_RESERVED.equals(event.eventType())) {
            return;
        }
        if (!guard.firstTime(event.eventId())) {
            log.info("Duplicate {} {} ignored", event.eventType(), event.eventId());
            return;
        }
        InventoryReserved reserved = codec.payload(event, InventoryReserved.class);
        UUID orderId = reserved.orderId();

        // Business-level idempotency: never charge the same order twice
        if (payments.existsById(orderId)) {
            log.info("Payment for order {} already processed, duplicate InventoryReserved ignored", orderId);
            return;
        }

        if (reserved.amount().compareTo(approvalLimit) <= 0) {
            payments.save(Payment.completed(orderId, reserved.customerId(), reserved.amount()));
            outbox.append(Topics.PAYMENT_EVENTS, orderId, new PaymentCompleted(orderId));
            log.info("Payment completed for order {}", orderId);
        } else {
            String reason = "Declined: amount " + reserved.amount() + " exceeds limit " + approvalLimit;
            payments.save(Payment.failed(orderId, reserved.customerId(), reserved.amount(), reason));
            outbox.append(Topics.PAYMENT_EVENTS, orderId, new PaymentFailed(orderId, reason));
            log.info("Payment failed for order {}: {}", orderId, reason);
        }
    }

    @Transactional(readOnly = true)
    public Payment get(UUID orderId) {
        return payments.findById(orderId).orElseThrow(() -> new PaymentNotFoundException(orderId));
    }
}

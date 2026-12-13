package com.example.shop.payment;

import com.example.shop.common.events.*;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;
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

    private static final Set<String> HANDLED = Set.of(EventTypes.INVENTORY_RESERVED, EventTypes.ORDER_CANCELLED);

    public PaymentService(PaymentRepository payments, OutboxWriter outbox, IdempotencyGuard guard, EventCodec codec,
                          @Value("${shop.payment.approval-limit:1000}") BigDecimal approvalLimit) {
        this.payments = payments;
        this.outbox = outbox;
        this.guard = guard;
        this.codec = codec;
        this.approvalLimit = approvalLimit;
    }

    @Transactional
    public void on(EventEnvelope event) {
        if (!HANDLED.contains(event.eventType())) {
            return;
        }
        if (!guard.firstTime(event.eventId())) {
            log.info("Duplicate {} {} ignored", event.eventType(), event.eventId());
            return;
        }
        switch (event.eventType()) {
            case EventTypes.INVENTORY_RESERVED -> charge(codec.payload(event, InventoryReserved.class));
            case EventTypes.ORDER_CANCELLED -> cancel(codec.payload(event, OrderCancelled.class));
            default -> { }
        }
    }

    private void charge(InventoryReserved reserved) {
        UUID orderId = reserved.orderId();
        // Business-level idempotency, AND the guard against charging a cancelled order
        if (payments.existsById(orderId)) {
            log.info("Payment for order {} already exists, InventoryReserved ignored", orderId);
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

    /** OrderCancelled can arrive BEFORE or AFTER InventoryReserved (different topics). Handle both. */
    private void cancel(OrderCancelled cancelled) {
        payments.findById(cancelled.orderId()).ifPresentOrElse(
                payment -> {
                    if (payment.refund("Refunded: " + cancelled.reason())) {
                        log.warn("Order {} cancelled after charge, payment REFUNDED", cancelled.orderId());
                    }
                },
                () -> {
                    payments.save(Payment.cancelled(cancelled.orderId(), cancelled.customerId(),
                            cancelled.amount(), "Cancelled before charge: " + cancelled.reason()));
                    log.info("Order {} cancelled before charge, payment blocked", cancelled.orderId());
                });
    }

    @Transactional(readOnly = true)
    public Payment get(UUID orderId) {
        return payments.findById(orderId).orElseThrow(() -> new PaymentNotFoundException(orderId));
    }
}

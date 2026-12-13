package com.example.shop.inventory;

import com.example.shop.common.events.EventEnvelope;
import com.example.shop.common.events.EventTypes;
import com.example.shop.common.events.InventoryRejected;
import com.example.shop.common.events.InventoryReserved;
import com.example.shop.common.events.OrderCreated;
import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;
import java.util.UUID;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private static final Set<String> HANDLED = Set.of(
            EventTypes.ORDER_CREATED, EventTypes.PAYMENT_FAILED, EventTypes.ORDER_CANCELLED);

    private final StockRepository stock;
    private final ReservationRepository reservations;
    private final OutboxWriter outbox;
    private final IdempotencyGuard guard;
    private final EventCodec codec;

    public InventoryService(StockRepository stock, ReservationRepository reservations,
                            OutboxWriter outbox, IdempotencyGuard guard, EventCodec codec) {
        this.stock = stock;
        this.reservations = reservations;
        this.outbox = outbox;
        this.guard = guard;
        this.codec = codec;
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
            case EventTypes.ORDER_CREATED -> reserve(codec.payload(event, OrderCreated.class));
            case EventTypes.PAYMENT_FAILED, EventTypes.ORDER_CANCELLED -> release(event.orderId());
            default -> { }
        }
    }

    /** Saga step 2: reserve stock, or reject the order. */
    private void reserve(OrderCreated order) {
        // Business-level idempotency: this order was already handled, possibly with a different eventId
        if (reservations.existsById(order.orderId())) {
            log.info("Order {} already has a reservation, duplicate OrderCreated ignored", order.orderId());
            return;
        }

        // Atomic check-and-decrement in ONE SQL statement: no read-modify-write, so no version conflict.
        // Concurrent updates on the same row wait for each other's row lock instead of failing.
        int updated = stock.tryReserve(order.productId(), order.quantity());

        if (updated == 0) {
            String reason = stock.existsById(order.productId())
                    ? "Insufficient stock"
                    : "Unknown product " + order.productId();
            outbox.append(Topics.INVENTORY_EVENTS, order.orderId(), new InventoryRejected(order.orderId(), reason));
            afterCommit(() -> log.info("Order {} rejected: {}", order.orderId(), reason));
            return;
        }

        //try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } // TEMP: widen race window

        reservations.save(new Reservation(order.orderId(), order.productId(), order.quantity()));
        outbox.append(Topics.INVENTORY_EVENTS, order.orderId(),
                new InventoryReserved(order.orderId(), order.customerId(), order.amount()));
        afterCommit(() -> log.info("Reserved {} x {} for order {}", order.quantity(), order.productId(), order.orderId()));
    }

    /** Compensating transaction: payment failed, so put the stock back. */
    private void release(UUID orderId) {
        reservations.findById(orderId).filter(Reservation::isActive).ifPresent(reservation -> {
            stock.release(reservation.getProductId(), reservation.getQuantity());
            reservation.release();
            afterCommit(() -> log.info("Compensated: released {} x {} for order {}",
                    reservation.getQuantity(), reservation.getProductId(), orderId));
        });
    }

    /** Runs the action only if the current transaction commits; logs never claim work that was rolled back. */
    private static void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    @Transactional(readOnly = true)
    public Stock stockFor(String productId) {
        return stock.findById(productId).orElseThrow(() -> new UnknownProductException(productId));
    }
}

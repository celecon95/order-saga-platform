package com.example.shop.order;

import com.example.shop.common.events.*;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private static final Set<String> HANDLED = Set.of(
            EventTypes.INVENTORY_RESERVED,
            EventTypes.INVENTORY_REJECTED,
            EventTypes.PAYMENT_COMPLETED,
            EventTypes.PAYMENT_FAILED);

    private final OrderRepository orders;
    private final OutboxWriter outbox;
    private final IdempotencyGuard guard;
    private final EventCodec codec;
    TransactionTemplate tx;

    public OrderService(OrderRepository orders, OutboxWriter outbox, IdempotencyGuard guard, EventCodec codec,
                        PlatformTransactionManager txManager) {
        this.orders = orders;
        this.outbox = outbox;
        this.guard = guard;
        this.codec = codec;
        this.tx = new TransactionTemplate(txManager);
    }

    public record PlaceResult(Order order, boolean replayed) {
    }

    /**
     * NOT @Transactional on purpose: the unique-index violation only surfaces at COMMIT,
     * so the commit must happen inside this method (via TransactionTemplate) for us to catch it.
     */
    public PlaceResult place(CreateOrderRequest request, String idempotencyKey) {
        if (idempotencyKey != null) {
            Optional<Order> existing = orders.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return replay(existing.get(), request, idempotencyKey);
            }
        }
        try {
            Order order = tx.execute(status -> createInTx(request, idempotencyKey));
            return new PlaceResult(order, false);
        } catch (DataIntegrityViolationException e) {
            // Lost the race: a concurrent request with the same key committed first
            if (idempotencyKey == null) {
                throw e;
            }
            Order winner = orders.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
            return replay(winner, request, idempotencyKey);
        }
    }

    private PlaceResult replay(Order existing, CreateOrderRequest r, String key) {
        if (!existing.matches(r.customerId(), r.productId(), r.quantity(), r.amount())) {
            throw new IdempotencyKeyConflictException(key);
        }
        log.info("Idempotent replay of order {} for key {}", existing.getId(), key);
        return new PlaceResult(existing, true);
    }

    private Order createInTx(CreateOrderRequest request, String idempotencyKey) {
        Order order = orders.save(Order.place(request.customerId(), request.productId(),
                request.quantity(), request.amount(), idempotencyKey));
        outbox.append(Topics.ORDER_EVENTS, order.getId(), new OrderCreated(
                order.getId(), order.getCustomerId(), order.getProductId(), order.getQuantity(), order.getAmount()));
        log.info("Order {} placed, saga started", order.getId());
        return order;
    }

    @Transactional(readOnly = true)
    public Order get(UUID id) {
        return orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    /** Reacts to inventory and payment outcomes and moves the order to its final state. */
    @Transactional
    public void on(EventEnvelope event) {
        if (!HANDLED.contains(event.eventType())) {
            return;
        }
        if (!guard.firstTime(event.eventId())) {
            log.info("Duplicate {} {} ignored", event.eventType(), event.eventId());
            return;
        }
        Order order = get(event.orderId());
        boolean changed = switch (event.eventType()) {
            case EventTypes.INVENTORY_RESERVED -> order.markInventoryReserved();
            case EventTypes.PAYMENT_COMPLETED -> order.confirm();
            case EventTypes.INVENTORY_REJECTED -> order.cancel(codec.payload(event, InventoryRejected.class).reason());
            case EventTypes.PAYMENT_FAILED -> order.cancel(codec.payload(event, PaymentFailed.class).reason());
            default -> false;
        };
        log.info("Order {} {} after {} (changed={})", order.getId(), order.getStatus(), event.eventType(), changed);
    }

    /**
     * Cancels one stuck order in its own transaction and tells the other services.
     * Re-checks the state inside the transaction: the order may have completed
     * between the job's query and now.
     */
    @Transactional
    public boolean expire(UUID orderId, Instant cutoff) {
        Order order = get(orderId);
        if (order.getStatus().isTerminal() || !order.getCreatedAt().isBefore(cutoff)) {
            return false;
        }
        String reason = "Timed out in status " + order.getStatus();
        order.cancel(reason);
        outbox.append(Topics.ORDER_EVENTS, order.getId(),
                new OrderCancelled(order.getId(), order.getCustomerId(), order.getAmount(), reason));
        return true;
    }
}

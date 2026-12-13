package com.example.shop.order;

import com.example.shop.common.events.EventEnvelope;
import com.example.shop.common.events.EventTypes;
import com.example.shop.common.events.InventoryRejected;
import com.example.shop.common.events.OrderCreated;
import com.example.shop.common.events.PaymentFailed;
import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public OrderService(OrderRepository orders, OutboxWriter outbox, IdempotencyGuard guard, EventCodec codec) {
        this.orders = orders;
        this.outbox = outbox;
        this.guard = guard;
        this.codec = codec;
    }

    /** Saga step 1: the order row and the OrderCreated event commit atomically. */
    @Transactional
    public Order create(CreateOrderRequest request) {
        Order order = orders.save(Order.place(
                request.customerId(), request.productId(), request.quantity(), request.amount()));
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
}

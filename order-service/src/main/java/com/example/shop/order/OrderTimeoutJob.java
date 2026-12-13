package com.example.shop.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Component
public class OrderTimeoutJob {

    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutJob.class);
    private static final EnumSet<OrderStatus> OPEN = EnumSet.of(OrderStatus.PENDING, OrderStatus.INVENTORY_RESERVED);

    private final OrderRepository orders;
    private final OrderService service;
    private final long timeoutSeconds;

    public OrderTimeoutJob(OrderRepository orders, OrderService service,
                           @Value("${shop.saga.timeout-seconds:120}") long timeoutSeconds) {
        this.orders = orders;
        this.service = service;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Scheduled(fixedDelayString = "${shop.saga.timeout-check-interval-ms:30000}")
    public void cancelStuckOrders() {
        Instant cutoff = Instant.now().minusSeconds(timeoutSeconds);
        List<UUID> stuck = orders.findStuckOrderIds(OPEN, cutoff, PageRequest.of(0, 100));
        for (UUID id : stuck) {
            try {
                if (service.expire(id, cutoff)) {
                    log.warn("Order {} cancelled by saga timeout", id);
                }
            } catch (ObjectOptimisticLockingFailureException e) {
                // A saga event updated the order at the same moment. Fine: re-checked on the next run.
                log.info("Order {} changed concurrently, skipping this run", id);
            }
        }
    }
}
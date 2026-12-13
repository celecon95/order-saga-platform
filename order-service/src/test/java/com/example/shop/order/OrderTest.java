package com.example.shop.order;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class OrderTest {

    private Order newOrder() {
        return Order.place("C-1", "P-100", 2, new BigDecimal("50.00"), null);
    }

    @Test
    void newOrderIsPending() {
        assertThat(newOrder().getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void happyPath() {
        Order order = newOrder();
        assertThat(order.markInventoryReserved()).isTrue();
        assertThat(order.confirm()).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void lateInventoryReservedDoesNotUndoConfirmation() {
        Order order = newOrder();
        order.confirm();                       // PaymentCompleted arrived first
        assertThat(order.markInventoryReserved()).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void cancelledOrderStaysCancelled() {
        Order order = newOrder();
        order.cancel("Insufficient stock");
        assertThat(order.confirm()).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancelReason()).isEqualTo("Insufficient stock");
    }
}

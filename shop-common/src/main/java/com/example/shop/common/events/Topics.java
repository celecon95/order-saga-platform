package com.example.shop.common.events;

/**
 * One topic per producing service. A service only ever writes to its own topic.
 */
public final class Topics {

    public static final String ORDER_EVENTS = "order-events";
    public static final String INVENTORY_EVENTS = "inventory-events";
    public static final String PAYMENT_EVENTS = "payment-events";

    private Topics() {
    }
}

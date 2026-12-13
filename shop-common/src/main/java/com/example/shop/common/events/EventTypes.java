package com.example.shop.common.events;

/**
 * Compile-time constants so consumers can use them in {@code switch} statements.
 * Each value must equal the simple class name of the matching record
 * (enforced by EventTypesTest).
 */
public final class EventTypes {

    public static final String ORDER_CREATED = "OrderCreated";
    public static final String INVENTORY_RESERVED = "InventoryReserved";
    public static final String INVENTORY_REJECTED = "InventoryRejected";
    public static final String PAYMENT_COMPLETED = "PaymentCompleted";
    public static final String PAYMENT_FAILED = "PaymentFailed";

    public static final String ORDER_CANCELLED = "OrderCancelled";

    private EventTypes() {
    }
}

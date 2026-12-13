package com.example.shop.common.events;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EventTypesTest {

    @Test
    void constantsMatchRecordClassNames() {
        assertThat(EventTypes.ORDER_CREATED).isEqualTo(OrderCreated.class.getSimpleName());
        assertThat(EventTypes.INVENTORY_RESERVED).isEqualTo(InventoryReserved.class.getSimpleName());
        assertThat(EventTypes.INVENTORY_REJECTED).isEqualTo(InventoryRejected.class.getSimpleName());
        assertThat(EventTypes.PAYMENT_COMPLETED).isEqualTo(PaymentCompleted.class.getSimpleName());
        assertThat(EventTypes.PAYMENT_FAILED).isEqualTo(PaymentFailed.class.getSimpleName());
        assertThat(EventTypes.ORDER_CANCELLED).isEqualTo(OrderCancelled.class.getSimpleName());
    }
}

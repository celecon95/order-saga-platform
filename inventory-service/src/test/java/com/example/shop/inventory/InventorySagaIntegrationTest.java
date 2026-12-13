package com.example.shop.inventory;

import com.example.shop.common.events.EventTypes;
import com.example.shop.common.events.OrderCreated;
import com.example.shop.common.events.PaymentFailed;
import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Drives Inventory exactly as production does: events in via Kafka,
 * results checked in its own database and outbox.
 */
class InventorySagaIntegrationTest extends AbstractIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired EventCodec codec;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void resetStock() {
        jdbc.update("update stock set available = 10 where product_id = 'P-100'");
    }

    @Test
    void reservesStockAndPublishesInventoryReserved() {
        UUID orderId = UUID.randomUUID();

        publish(Topics.ORDER_EVENTS, orderId, orderCreated(orderId, "P-100", 3));

        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(available("P-100")).isEqualTo(7);
            assertThat(publishedEvents(orderId)).containsExactly(EventTypes.INVENTORY_RESERVED);
        });
    }

    @Test
    void rejectsWhenOutOfStock() {
        UUID orderId = UUID.randomUUID();

        publish(Topics.ORDER_EVENTS, orderId, orderCreated(orderId, "P-200", 1));

        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(publishedEvents(orderId)).containsExactly(EventTypes.INVENTORY_REJECTED));
        assertThat(reservationStatus(orderId)).isEmpty();
    }

    @Test
    void releasesStockWhenPaymentFails() {
        UUID orderId = UUID.randomUUID();
        publish(Topics.ORDER_EVENTS, orderId, orderCreated(orderId, "P-100", 4));
        await().atMost(TIMEOUT).until(() -> available("P-100") == 6);

        publish(Topics.PAYMENT_EVENTS, orderId, new PaymentFailed(orderId, "declined"));

        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(available("P-100")).isEqualTo(10);
            assertThat(reservationStatus(orderId)).containsExactly("RELEASED");
        });
    }

    @Test
    void sameOrderWithNewEventIdIsReservedOnlyOnce() {
        UUID orderId = UUID.randomUUID();
        OrderCreated event = orderCreated(orderId, "P-100", 2);

        publish(Topics.ORDER_EVENTS, orderId, event);   // codec.wrap() gives each a new eventId
        publish(Topics.ORDER_EVENTS, orderId, event);

        await().atMost(TIMEOUT).until(() -> available("P-100") == 8);
        // and it must STAY 8: the duplicate must not reserve again
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(5))
                .until(() -> available("P-100") == 8);
        assertThat(publishedEvents(orderId)).containsExactly(EventTypes.INVENTORY_RESERVED);
    }

    // --- helpers -------------------------------------------------------------

    private static OrderCreated orderCreated(UUID orderId, String productId, int qty) {
        return new OrderCreated(orderId, "C-1", productId, qty, new BigDecimal("99.00"));
    }

    private void publish(String topic, UUID orderId, Object event) {
        kafka.send(topic, orderId.toString(), codec.write(codec.wrap(orderId, event))).join();
    }

    private int available(String productId) {
        return jdbc.queryForObject("select available from stock where product_id = ?", Integer.class, productId);
    }

    /** Event types this service actually published to Kafka for the order (outbox rows marked as sent). */
    private List<String> publishedEvents(UUID orderId) {
        return jdbc.queryForList("""
                select event_type from outbox_event
                where message_key = ? and published_at is not null
                order by created_at
                """, String.class, orderId.toString());
    }

    private List<String> reservationStatus(UUID orderId) {
        return jdbc.queryForList("select status from reservation where order_id = ?", String.class, orderId);
    }
}
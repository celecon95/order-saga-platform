package com.example.shop.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Saga state lives on the aggregate. Transition methods are tolerant of
 * out-of-order delivery: Order listens to two topics (inventory-events and
 * payment-events), and Kafka only guarantees order WITHIN a partition of ONE topic,
 * so PaymentCompleted can arrive before InventoryReserved.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "product_id", nullable = false)
    private String productId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(name = "cancel_reason")
    private String cancelReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Version
    private long version;

    protected Order() {
        // for JPA
    }

    private Order(UUID id, String customerId, String productId, int quantity, BigDecimal amount) {
        this.id = id;
        this.customerId = customerId;
        this.productId = productId;
        this.quantity = quantity;
        this.amount = amount;
        this.status = OrderStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public static Order place(String customerId, String productId, int quantity, BigDecimal amount, String idempotencyKey) {
        Order order = new Order(UUID.randomUUID(), customerId, productId, quantity, amount);
        order.idempotencyKey = idempotencyKey;
        return order;
    }

    /** Same key must mean the same request. */
    public boolean matches(String customerId, String productId, int quantity, BigDecimal amount) {
        return this.customerId.equals(customerId)
                && this.productId.equals(productId)
                && this.quantity == quantity
                && this.amount.compareTo(amount) == 0;
    }

    /** @return true if the state changed */
    public boolean markInventoryReserved() {
        if (status != OrderStatus.PENDING) {
            return false;
        }
        status = OrderStatus.INVENTORY_RESERVED;
        touch();
        return true;
    }

    /** @return true if the state changed */
    public boolean confirm() {
        if (status.isTerminal()) {
            return false;
        }
        status = OrderStatus.CONFIRMED;
        touch();
        return true;
    }

    /** @return true if the state changed */
    public boolean cancel(String reason) {
        if (status.isTerminal()) {
            return false;
        }
        status = OrderStatus.CANCELLED;
        cancelReason = reason;
        touch();
        return true;
    }

    private void touch() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

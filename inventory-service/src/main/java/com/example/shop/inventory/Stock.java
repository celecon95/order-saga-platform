package com.example.shop.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Optimistic locking (@Version) protects against two concurrent reservations
 * overselling the same product. A conflict throws, the transaction rolls back and
 * the Kafka error handler retries the message.
 */
@Entity
@Table(name = "stock")
public class Stock {

    @Id
    @Column(name = "product_id")
    private String productId;

    @Column(nullable = false)
    private int available;

    @Version
    private long version;

    protected Stock() {
        // for JPA
    }

    public Stock(String productId, int available) {
        this.productId = productId;
        this.available = available;
    }

    public boolean canReserve(int quantity) {
        return available >= quantity;
    }

    public void reserve(int quantity) {
        if (!canReserve(quantity)) {
            throw new IllegalStateException("Only " + available + " of " + productId + " available");
        }
        available -= quantity;
    }

    public void release(int quantity) {
        available += quantity;
    }

    public String getProductId() {
        return productId;
    }

    public int getAvailable() {
        return available;
    }

    public long getVersion() {
        return version;
    }
}

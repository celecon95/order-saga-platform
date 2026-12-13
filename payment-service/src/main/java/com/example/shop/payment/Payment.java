package com.example.shop.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment")
public class Payment {

    public enum Status { COMPLETED, FAILED, CANCELLED, REFUNDED }

    @Id
    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Payment() {
        // for JPA
    }

    private Payment(UUID orderId, String customerId, BigDecimal amount, Status status, String reason) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.amount = amount;
        this.status = status;
        this.reason = reason;
        this.createdAt = Instant.now();
    }

    public static Payment completed(UUID orderId, String customerId, BigDecimal amount) {
        return new Payment(orderId, customerId, amount, Status.COMPLETED, null);
    }

    public static Payment failed(UUID orderId, String customerId, BigDecimal amount, String reason) {
        return new Payment(orderId, customerId, amount, Status.FAILED, reason);
    }

    /** Order was cancelled before we charged: this row blocks any late InventoryReserved. */
    public static Payment cancelled(UUID orderId, String customerId, BigDecimal amount, String reason) {
        return new Payment(orderId, customerId, amount, Status.CANCELLED, reason);
    }

    /** @return true if money was actually returned */
    public boolean refund(String reason) {
        if (status != Status.COMPLETED) {
            return false;
        }
        status = Status.REFUNDED;
        this.reason = reason;
        return true;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Status getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

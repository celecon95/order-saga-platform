package com.example.shop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String customerId,
        String productId,
        int quantity,
        BigDecimal amount,
        OrderStatus status,
        String cancelReason,
        Instant createdAt,
        Instant updatedAt) {

    static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getCustomerId(), o.getProductId(), o.getQuantity(),
                o.getAmount(), o.getStatus(), o.getCancelReason(), o.getCreatedAt(), o.getUpdatedAt());
    }
}

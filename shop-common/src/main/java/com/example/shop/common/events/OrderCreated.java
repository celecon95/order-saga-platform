package com.example.shop.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderCreated(UUID orderId, String customerId, String productId, int quantity, BigDecimal amount) {
}

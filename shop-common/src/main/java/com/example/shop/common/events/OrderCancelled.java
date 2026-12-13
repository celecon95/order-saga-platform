package com.example.shop.common.events;

import java.math.BigDecimal;
import java.util.UUID;

/** Published by Order when it gives up on a saga; carries what Payment needs to refund. */
public record OrderCancelled(UUID orderId, String customerId, BigDecimal amount, String reason) {
}
package com.example.shop.common.events;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Carries what Payment needs, so Payment never has to call Order synchronously.
 */
public record InventoryReserved(UUID orderId, String customerId, BigDecimal amount) {
}

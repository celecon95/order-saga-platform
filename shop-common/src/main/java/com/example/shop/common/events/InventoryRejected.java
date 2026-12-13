package com.example.shop.common.events;

import java.util.UUID;

public record InventoryRejected(UUID orderId, String reason) {
}

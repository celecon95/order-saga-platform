package com.example.shop.common.events;

import java.util.UUID;

public record PaymentFailed(UUID orderId, String reason) {
}

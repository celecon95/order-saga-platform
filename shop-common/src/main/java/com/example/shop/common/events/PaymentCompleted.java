package com.example.shop.common.events;

import java.util.UUID;

public record PaymentCompleted(UUID orderId) {
}

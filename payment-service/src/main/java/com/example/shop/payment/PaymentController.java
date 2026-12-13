package com.example.shop.payment;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RestController
public class PaymentController {

    public record PaymentResponse(UUID orderId, String customerId, BigDecimal amount,
                                  Payment.Status status, String reason, Instant createdAt) {
    }

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @GetMapping("/payments/{orderId}")
    public PaymentResponse get(@PathVariable UUID orderId) {
        Payment p = service.get(orderId);
        return new PaymentResponse(p.getOrderId(), p.getCustomerId(), p.getAmount(),
                p.getStatus(), p.getReason(), p.getCreatedAt());
    }
}

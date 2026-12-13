package com.example.shop.order;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    /**
     * 202 Accepted, not 201: the order is only PENDING; the saga decides the outcome
     * asynchronously. Clients poll GET /orders/{id}.
     *
     * EXERCISE: accept an Idempotency-Key header so a client retry never creates two orders.
     */
    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderService.PlaceResult result = service.place(request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("Idempotent-Replayed", String.valueOf(result.replayed()))
                .body(OrderResponse.from(result.order()));
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id) {
        return OrderResponse.from(service.get(id));
    }
}

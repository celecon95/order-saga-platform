package com.example.shop.inventory;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StockController {

    public record StockResponse(String productId, int available) {
    }

    private final InventoryService service;

    public StockController(InventoryService service) {
        this.service = service;
    }

    @GetMapping("/stock/{productId}")
    public StockResponse get(@PathVariable String productId) {
        Stock stock = service.stockFor(productId);
        return new StockResponse(stock.getProductId(), stock.getAvailable());
    }
}

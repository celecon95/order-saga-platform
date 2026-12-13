package com.example.shop.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class UnknownProductException extends RuntimeException {

    public UnknownProductException(String productId) {
        super("Product " + productId + " not found");
    }
}

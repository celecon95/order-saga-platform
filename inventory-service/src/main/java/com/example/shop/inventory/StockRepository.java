package com.example.shop.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface StockRepository extends JpaRepository<Stock, String> {

    /** @return 1 if reserved, 0 if the product is unknown or doesn't have enough stock */
    @Modifying
    @Query("""
           update Stock s
           set s.available = s.available - :qty, s.version = s.version + 1
           where s.productId = :productId and s.available >= :qty
           """)
    int tryReserve(String productId, int qty);

    @Modifying
    @Query("""
           update Stock s
           set s.available = s.available + :qty, s.version = s.version + 1
           where s.productId = :productId
           """)
    int release(String productId, int qty);
}

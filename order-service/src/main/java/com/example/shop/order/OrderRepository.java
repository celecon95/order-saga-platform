package com.example.shop.order;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    @Query("""
           select o.id from Order o
           where o.status in :statuses and o.createdAt < :cutoff
           order by o.createdAt
           """)
    List<UUID> findStuckOrderIds(Collection<OrderStatus> statuses, Instant cutoff, Pageable page);

    Optional<Order> findByIdempotencyKey(String idempotencyKey);
}
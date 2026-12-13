package com.example.shop.common.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Locks up to 100 unpublished rows for this transaction. Rows already locked by another
     * relay instance are skipped, not waited on, so two instances never publish the same row.
     */
    @Query(value = """
            select * from outbox_event
            where published_at is null
            order by created_at
            limit 100
            for update skip locked
            """, nativeQuery = true)
    List<OutboxEvent> lockNextBatch();
}

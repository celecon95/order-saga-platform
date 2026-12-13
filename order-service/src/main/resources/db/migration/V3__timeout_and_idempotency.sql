-- Saga timeout: the job only scans open orders, so a partial index keeps it cheap
create index ix_orders_open_by_age on orders (created_at)
    where status in ('PENDING', 'INVENTORY_RESERVED');

-- Idempotency-Key: unique, but NULL allowed (Postgres allows many NULLs in a unique index)
alter table orders add column idempotency_key varchar(100);
create unique index ux_orders_idempotency_key on orders (idempotency_key);
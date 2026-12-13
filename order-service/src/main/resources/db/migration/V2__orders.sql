create table orders (
    id             uuid primary key,
    customer_id    varchar(100)   not null,
    product_id     varchar(100)   not null,
    quantity       int            not null check (quantity > 0),
    amount         numeric(12, 2) not null check (amount > 0),
    status         varchar(30)    not null,
    cancel_reason  varchar(500),
    created_at     timestamptz    not null,
    updated_at     timestamptz    not null,
    version        bigint         not null
);

create index ix_orders_customer on orders (customer_id);

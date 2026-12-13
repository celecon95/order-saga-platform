create table payment (
    order_id     uuid primary key,
    customer_id  varchar(100)   not null,
    amount       numeric(12, 2) not null,
    status       varchar(20)    not null,
    reason       varchar(500),
    created_at   timestamptz    not null
);

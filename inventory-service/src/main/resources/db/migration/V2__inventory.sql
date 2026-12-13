create table stock (
    product_id  varchar(100) primary key,
    available   int    not null check (available >= 0),
    version     bigint not null
);

create table reservation (
    order_id    uuid primary key,
    product_id  varchar(100) not null references stock (product_id),
    quantity    int          not null,
    status      varchar(20)  not null,
    created_at  timestamptz  not null
);

-- Demo data:
--   P-100  normal product
--   P-200  always out of stock      -> InventoryRejected path
--   P-300  plenty of stock
insert into stock (product_id, available, version) values
    ('P-100', 10, 0),
    ('P-200', 0, 0),
    ('P-300', 100, 0);

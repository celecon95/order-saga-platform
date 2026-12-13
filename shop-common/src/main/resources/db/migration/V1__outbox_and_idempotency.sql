-- Shared by every service. Each service runs it against ITS OWN database.
-- Service-specific migrations start at V2.

create table outbox_event (
    id            uuid primary key,
    topic         varchar(200) not null,
    message_key   varchar(200) not null,
    event_type    varchar(100) not null,
    payload       text         not null,
    created_at    timestamptz  not null,
    published_at  timestamptz
);

-- Partial index: the relay only ever looks for unpublished rows.
create index ix_outbox_unpublished on outbox_event (created_at) where published_at is null;

create table processed_event (
    event_id      uuid primary key,
    processed_at  timestamptz not null
);

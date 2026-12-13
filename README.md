# App 1: Order Saga Platform

Practice project for these assessment gaps: **end-to-end data consistency (sagas
and events)**, **distributed transactions**, **NoSQL design** and **advanced
concurrency**.

Stack: Java 25, Spring Boot 4.2, Spring Kafka, PostgreSQL 17, Apache Kafka 4 (KRaft), Flyway.

## Architecture

```
                 order-events             inventory-events           payment-events
 Order (8081) ───────────────► Inventory (8082) ───────────────► Payment (8083)
     ▲                              ▲    │                               │
     │      inventory-events        │    └──────── InventoryRejected ────┤
     └──────────────────────────────┼────────────────────────────────────┤
     ▲        payment-events        │   PaymentFailed (compensate)       │
     └──────────────────────────────┴────────────────────────────────────┘
```

Each service has **its own database** (`orderdb`, `inventorydb`, `paymentdb`) and
writes events only through its **outbox table**.

### Saga flows

```mermaid
sequenceDiagram
    participant C as Client
    participant O as Order
    participant I as Inventory
    participant P as Payment
    C->>O: POST /orders
    O->>O: save order PENDING + outbox OrderCreated (1 tx)
    O-->>C: 202 Accepted
    O--)I: OrderCreated
    alt stock available
        I->>I: reserve stock + outbox InventoryReserved
        I--)O: InventoryReserved
        I--)P: InventoryReserved
        alt amount <= 1000
            P--)O: PaymentCompleted → CONFIRMED
        else amount > 1000
            P--)O: PaymentFailed → CANCELLED
            P--)I: PaymentFailed → release stock (compensation)
        end
    else no stock
        I--)O: InventoryRejected → CANCELLED
    end
```

## Project layout

| Module | What's inside |
|---|---|
| `shop-common` | Event records, `EventEnvelope`, **outbox** (`OutboxWriter`, `OutboxRelay`), **idempotent consumer** (`IdempotencyGuard`), topic setup, shared Flyway V1 |
| `order-service` | REST API, `Order` aggregate with tolerant state machine |
| `inventory-service` | Stock reservation with optimistic locking, compensation |
| `payment-service` | Simulated gateway (declines amounts above 1000) |
| `docs/adr` | Architecture Decision Records: write one for every real choice |

## Run it

1. Start the infrastructure (needs Docker Desktop running):
   ```bash
   docker compose up -d
   ```
2. Build:
   ```bash
   mvn clean install
   ```
3. Start the three services. In IntelliJ, run `OrderServiceApplication`,
   `InventoryServiceApplication` and `PaymentServiceApplication`
   (or use `mvn -pl order-service spring-boot:run`, etc., in three terminals).
4. Open `requests.http` in IntelliJ and run the scenarios: happy path,
   out of stock, payment declined with compensation, and validation error.
5. Watch the events in Kafka UI: http://localhost:8090

## Things to try (and explain in an interview)

- **Kill Payment** while placing orders, then restart it. Orders stay
  `INVENTORY_RESERVED` and complete after the restart. Why is nothing lost?
- **Duplicate delivery:** in Kafka UI, re-produce an `OrderCreated` message with
  the same `eventId`. The logs show "Duplicate ... ignored". Where is that enforced,
  and why must it be in the same transaction?
- **Concurrency:** fire 50 parallel orders for `P-100` (stock 10), quantity 1 each.
  Exactly 10 should be confirmed. Which mechanism prevents overselling? (Hint: `@Version` on `Stock`.)
- Start **two instances** of Order (`--server.port=8091`). What goes wrong with the
  outbox relay? Fix it with `FOR UPDATE SKIP LOCKED`.

## Next steps for App 1

- [ ] **Catalog service on MongoDB**: model products for the access pattern
      "product page" (embed vs reference), add indexes, use a multi-document transaction
- [ ] **Product page aggregator**: call Catalog, Inventory and a pricing stub in parallel
      with `CompletableFuture` (`allOf`, `orTimeout`, `exceptionally`, custom executor);
      then try the same with virtual threads and structured concurrency
- [ ] **Orchestration variant** of the saga (+ ADR 0002 comparing it with choreography)
- [ ] **Dead-letter topics** with `DeadLetterPublishingRecoverer`
- [ ] **Saga timeout** job for orders stuck in `PENDING`
- [ ] **Integration tests** with Testcontainers (Postgres + Kafka) covering all three flows
- [ ] **Idempotency-Key** header on `POST /orders`
- [ ] Write up **CAP / PACELC** placement of Postgres, Mongo, Cassandra and Spanner

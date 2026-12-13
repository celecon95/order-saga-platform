# ADR 0001: Choreography saga with a transactional outbox

- **Status:** Accepted (to be revisited when the orchestration variant is built)
- **Date:** 2026-12

## Context

Placing an order touches three services, each with its own database: Order,
Inventory and Payment. A single ACID transaction across them is not possible
without distributed transactions (2PC/XA), which:

- needs every participant (including Kafka) to support XA,
- holds locks across network calls, which hurts availability and latency,
- has a coordinator that becomes a single point of failure.

We need the order to end in a consistent final state (CONFIRMED with stock
reserved and payment taken, or CANCELLED with nothing held) and we accept that it
is **eventually** consistent for a short period.

## Decision

1. **Saga, choreography style.** Each service reacts to the previous service's
   event and publishes its own. No central coordinator.
2. **Compensating actions** undo earlier steps: PaymentFailed causes Inventory
   to release the reservation and Order to cancel.
3. **Transactional outbox.** A service writes its business change and its
   outgoing event to its own DB in one local transaction. A poller publishes the
   event to Kafka afterwards. This removes the dual-write problem.
4. **At-least-once delivery + idempotent consumers.** The relay may publish an
   event twice; every consumer records processed event ids in the same
   transaction as its change and skips duplicates.
5. **Order id as the Kafka key**, so events for one order stay ordered within a
   topic. Order still tolerates out-of-order delivery across topics.

## Consequences

**Good**
- Services stay loosely coupled; adding a new reactor (e.g. Notification) does
  not change existing services.
- No distributed locks; each service can be down briefly without losing events.

**Bad**
- The overall flow is implicit: nobody "owns" the saga, so it is harder to see
  where an order is stuck. Mitigation: tracing (App 3) and order status.
- Cyclic event dependencies become likely as the number of steps grows.
- The API is asynchronous (202 Accepted + polling).

## Alternatives considered

| Option | Why not (for now) |
|---|---|
| 2PC / XA | Availability and lock cost; poor Kafka support |
| Orchestration saga (Order service or Temporal drives the steps) | Clearer flow and easier timeouts, but a central coordinator. **Build it next and compare.** |
| Debezium CDC instead of polling relay | Lower latency and no polling load, but more infrastructure. Revisit in App 3. |

## Follow-ups
- [ ] Build the orchestration variant and write ADR 0002 comparing them
- [ ] Add a saga timeout: orders stuck in PENDING for > N minutes get cancelled
- [ ] Handle concurrent outbox relays (`FOR UPDATE SKIP LOCKED`)

# ADR 002: Transactional Outbox vs Direct Event Publishing

## Status
Accepted

## Context
When persisting domain changes and publishing events, we face the **dual-write problem**: the database transaction and message broker publish must both succeed or both fail. If the database commits but broker publish fails, we lose events. If broker publishes but database rolls back, we have phantom events.

Options considered:
1. **Direct publish** - Publish to Kafka directly after DB commit
2. **Transactional outbox** - Write events to outbox table in same DB transaction, separate publisher reads and sends
3. **Dual-write with compensation** - Try both, compensate on failure

## Decision
We chose **transactional outbox pattern** for all services.

### Implementation
- Each service has an `outbox_events` table in its own database
- Business logic and outbox write happen in **single JPA transaction**
- Separate scheduled publisher (`OutboxPublisher`) reads unpublished events and sends to Kafka
- Events marked `published=true` only after broker **acknowledges** (not just sends)
- Retry logic with exponential backoff (max 3 retries)
- Dead letter status after max retries exceeded

## Consequences

### Positive
- **Atomicity**: Business data and events committed together or not at all
- **Reliability**: No lost events due to broker unavailability at commit time
- **Ordering**: Events published in same order as committed (per aggregate)
- **Replayability**: Outbox table serves as event store for debugging/replay
- **Broker independence**: Works with any message broker

### Negative
- **Latency**: Events published asynchronously (polling interval ~1s)
- **Complexity**: Additional publisher component, retry logic, dead letter handling
- **Duplicate risk**: At-least-once delivery (consumers must be idempotent)
- **Storage**: Outbox table grows; needs cleanup/archival strategy

## Duplicate Handling
- **Producer side**: Outbox publisher retries on failure; broker acks prevent data loss
- **Consumer side**: `processed_messages` table with unique `(consumer_name, event_id)` constraint
- **Semantics**: At-least-once delivery, **not** exactly-once
- **Documentation**: Clearly stated in README and API docs

## Alternatives Considered

### Direct Publish (Rejected)
```java
// Anti-pattern: dual write
orderRepository.save(order);
kafkaTemplate.send("topic", event); // Can fail after DB commit!
```
Risk: Event loss if broker down, or phantom events if DB rolls back.

### Kafka Transactions (Considered)
- Uses Kafka's transactional producer API
- Requires all services to use Kafka as "source of truth"
- More complex setup; ties to Kafka specifically
- Good alternative if event sourcing is used

### CDC (Change Data Capture) - Debezium (Considered)
- Reads DB transaction log, publishes to Kafka
- No code changes needed in services
- Operational complexity (Debezium connectors, schema registry)
- Overkill for this POC scope

## Configuration
```yaml
outbox:
  publisher:
    enabled: true
    batch-size: 100
    send-timeout-seconds: 10
    max-retries: 3
    poll-interval-ms: 1000
    topic-mapping:
      OrderCreated: order-events
      InventoryReserved: inventory-events
      # ...
```

## Monitoring
Key metrics to alert on:
- `outbox_events_pending_total` - Should stay near zero
- `outbox_events_failed_total` - Alert if increasing
- `outbox_publish_latency_seconds` - Publisher lag
- Dead letter queue size

## References
- [Transactional Outbox Pattern - Microsoft](https://learn.microsoft.com/en-us/azure/architecture/reference-architectures/saga/saga-orchestration-vs-choreography#transactional-outbox)
- [Event-Driven Architecture - Outbox Pattern](https://www.enterpriseintegrationpatterns.com/patterns/messaging/TransactionalOutbox.html)
- [Kafka Exactly-Once Semantics](https://kafka.apache.org/documentation/#exactlyonce_semantics)
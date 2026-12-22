# ADR 001: Saga Choreography vs Orchestration

## Status
Accepted

## Context
We need to implement a distributed saga pattern for order processing across multiple services (Order, Inventory, Payment). The key decision is whether to use **choreography** (event-driven, decentralized) or **orchestration** (centralized coordinator).

## Decision
We chose **choreography-based saga** for this POC.

### Choreography Approach
- Services publish and consume domain events
- No central coordinator; each service knows what to do next
- Order Service initiates by publishing `OrderCreated`
- Inventory Service consumes and publishes `InventoryReserved`/`InventoryRejected`
- Payment Service consumes and publishes `PaymentApproved`/`PaymentRejected`
- Order Service consumes results and publishes final state events

## Consequences

### Positive
- **Loose coupling**: Services don't need to know about each other, only events
- **Scalability**: Easy to add new participants (e.g., Notification service)
- **Resilience**: No single point of failure from orchestrator
- **Simplicity**: Less infrastructure; no orchestrator service to maintain
- **Domain alignment**: Events reflect actual business occurrences

### Negative
- **Implicit flow**: Harder to visualize end-to-end flow from code alone
- **Debugging complexity**: Distributed tracing required to follow saga
- **Cyclic dependencies risk**: Services may need to know about each other's events
- **Compensation complexity**: Rollback logic distributed across services

## When Orchestration Would Be Better
- Complex workflows with many steps and conditional logic
- Need for centralized visibility and control
- Human-in-the-loop approval steps
- Strict ordering requirements that are hard to express with events
- Team prefers explicit workflow definitions (e.g., BPMN)

## Implementation Notes
- Events are versioned (`eventVersion`) for schema evolution
- Correlation ID (`correlationId`) ties all events in a saga instance
- Aggregate ID (`aggregateId`) identifies the order aggregate
- Idempotent consumers prevent duplicate processing
- Transactional outbox ensures event publishing reliability

## References
- [Saga Pattern - Microservices.io](https://microservices.io/patterns/data/saga.html)
- [Choreography vs Orchestration - Microsoft](https://learn.microsoft.com/en-us/azure/architecture/reference-architectures/saga/saga-orchestration-vs-choreography)
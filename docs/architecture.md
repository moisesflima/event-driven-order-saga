# Architecture Documentation

## C4 Context Diagram

```mermaid
C4Context
title System Context - Event-Driven Order Saga

Person(customer, "Customer", "Places orders via API")
System(orderService, "Order Service", "Manages order lifecycle, publishes OrderCreated")
System(inventoryService, "Inventory Service", "Reserves/releases stock, publishes InventoryReserved/Rejected")
System(paymentService, "Payment Service", "Processes payments, publishes PaymentApproved/Rejected")
System(notificationService, "Notification Consumer", "Sends confirmation/cancellation notifications")
System_Ext(kafka, "Apache Kafka", "Event backbone for service communication")
System_Ext(postgres, "PostgreSQL", "Per-service databases with outbox tables")

Rel(customer, orderService, "POST /api/orders", "HTTPS/JSON")
Rel(orderService, kafka, "Publishes OrderCreated", "Async/Kafka")
Rel(kafka, inventoryService, "Consumes OrderCreated", "Async/Kafka")
Rel(kafka, paymentService, "Consumes InventoryReserved", "Async/Kafka")
Rel(inventoryService, kafka, "Publishes InventoryReserved/Rejected", "Async/Kafka")
Rel(paymentService, kafka, "Publishes PaymentApproved/Rejected", "Async/Kafka")
Rel(kafka, orderService, "Consumes results", "Async/Kafka")
Rel(orderService, kafka, "Publishes OrderConfirmed/Cancelled", "Async/Kafka")
Rel(kafka, notificationService, "Consumes final events", "Async/Kafka")
Rel(orderService, postgres, "Reads/Writes orders + outbox", "JDBC")
Rel(inventoryService, postgres, "Reads/Writes inventory + outbox", "JDBC")
Rel(paymentService, postgres, "Reads/Writes payments + outbox", "JDBC")
```

## C4 Container Diagram

```mermaid
C4Container
title Container Diagram - Event-Driven Order Saga

Container_Boundary(orderBoundary, "Order Service") {
    Container(orderApi, "Order API", "Spring Boot WebMVC", "REST endpoints for order CRUD")
    Container(orderApp, "Order Application", "Spring Boot", "Saga orchestration, state machine")
    Container(orderOutbox, "Outbox Publisher", "Spring Scheduler", "Publishes events to Kafka")
    ContainerDb(orderDb, "Order Database", "PostgreSQL", "Orders, outbox_events, processed_messages")
}

Container_Boundary(inventoryBoundary, "Inventory Service") {
    Container(invApi, "Inventory API", "Spring Boot", "Internal/admin endpoints")
    Container(invApp, "Inventory Application", "Spring Boot", "Reservation logic")
    Container(invOutbox, "Outbox Publisher", "Spring Scheduler", "Publishes events to Kafka")
    ContainerDb(invDb, "Inventory Database", "PostgreSQL", "Inventory items, reservations, outbox")
}

Container_Boundary(paymentBoundary, "Payment Service") {
    Container(payApi, "Payment API", "Spring Boot", "Internal/admin endpoints")
    Container(payApp, "Payment Application", "Spring Boot", "Payment processing (demo logic)")
    Container(payOutbox, "Outbox Publisher", "Spring Scheduler", "Publishes events to Kafka")
    ContainerDb(payDb, "Payment Database", "PostgreSQL", "Payments, outbox_events, processed_messages")
}

Container_Boundary(notificationBoundary, "Notification Consumer") {
    Container(notifApp, "Notification Consumer", "Spring Boot", "Consumes final events, logs notifications")
}

Container(kafka, "Apache Kafka", "Event Streaming", "Topics: order-events, inventory-events, payment-events")

Rel(orderApi, orderApp, "Calls", "In-process")
Rel(orderApp, orderDb, "Reads/Writes", "JDBC/JPA")
Rel(orderApp, orderOutbox, "Writes events", "In-process")
Rel(orderOutbox, kafka, "Publishes", "Kafka Producer API")
Rel(kafka, orderApp, "Consumes", "Kafka Consumer API")

Rel(invApp, invDb, "Reads/Writes", "JDBC/JPA")
Rel(invApp, invOutbox, "Writes events", "In-process")
Rel(invOutbox, kafka, "Publishes", "Kafka Producer API")
Rel(kafka, invApp, "Consumes", "Kafka Consumer API")

Rel(payApp, payDb, "Reads/Writes", "JDBC/JPA")
Rel(payApp, payOutbox, "Writes events", "In-process")
Rel(payOutbox, kafka, "Publishes", "Kafka Producer API")
Rel(kafka, payApp, "Consumes", "Kafka Consumer API")

Rel(kafka, notifApp, "Consumes", "Kafka Consumer API")
```

## Sequence Diagram: Successful Order Flow

```mermaid
sequenceDiagram
    participant Client
    participant OrderAPI
    participant OrderDB
    participant Kafka
    participant InventorySvc
    participant PaymentSvc
    participant NotificationSvc

    Client->>OrderAPI: POST /api/orders {customerId, items[]}
    OrderAPI->>OrderDB: BEGIN TRANSACTION
    OrderAPI->>OrderDB: INSERT order (PENDING)
    OrderAPI->>OrderDB: INSERT outbox_event (OrderCreated)
    OrderAPI->>OrderDB: COMMIT
    OrderAPI-->>Client: 202 Accepted {orderId, status: PENDING}

    OrderOutbox->>Kafka: PUBLISH OrderCreated (partition=orderId)
    Kafka->>InventorySvc: CONSUME OrderCreated
    InventorySvc->>InvDB: BEGIN TRANSACTION
    InventorySvc->>InvDB: CHECK stock & RESERVE
    InventorySvc->>InvDB: INSERT reservation
    InventorySvc->>InvDB: INSERT outbox_event (InventoryReserved)
    InventorySvc->>InvDB: COMMIT
    InvOutbox->>Kafka: PUBLISH InventoryReserved
    Kafka->>PaymentSvc: CONSUME InventoryReserved
    PaymentSvc->>PayDB: BEGIN TRANSACTION
    PaymentSvc->>PayDB: INSERT payment (PENDING)
    PaymentSvc->>PayDB: PROCESS payment (demo logic)
    PaymentSvc->>PayDB: UPDATE payment (APPROVED)
    PaymentSvc->>PayDB: INSERT outbox_event (PaymentApproved)
    PaymentSvc->>PayDB: COMMIT
    PayOutbox->>Kafka: PUBLISH PaymentApproved
    Kafka->>OrderSvc: CONSUME PaymentApproved
    OrderSvc->>OrderDB: BEGIN TRANSACTION
    OrderSvc->>OrderDB: UPDATE order (CONFIRMED)
    OrderSvc->>OrderDB: INSERT outbox_event (OrderConfirmed)
    OrderSvc->>OrderDB: COMMIT
    OrderOutbox->>Kafka: PUBLISH OrderConfirmed
    Kafka->>NotificationSvc: CONSUME OrderConfirmed
    NotificationSvc->>NotificationSvc: LOG "Order confirmed notification"
```

## Sequence Diagram: Payment Rejected (Compensation)

```mermaid
sequenceDiagram
    participant Client
    participant OrderAPI
    participant OrderDB
    participant Kafka
    participant InventorySvc
    participant PaymentSvc

    Note over Client,PaymentSvc: Same as success until PaymentApproved/Rejected

    PaymentSvc->>PayDB: BEGIN TRANSACTION
    PaymentSvc->>PayDB: UPDATE payment (REJECTED, reason="declined")
    PaymentSvc->>PayDB: INSERT outbox_event (PaymentRejected)
    PaymentSvc->>PayDB: COMMIT
    PayOutbox->>Kafka: PUBLISH PaymentRejected

    Kafka->>OrderSvc: CONSUME PaymentRejected
    OrderSvc->>OrderDB: BEGIN TRANSACTION
    OrderSvc->>OrderDB: UPDATE order (CANCELLED, reason="Payment rejected")
    OrderSvc->>OrderDB: INSERT outbox_event (ReleaseInventory per item)
    OrderSvc->>OrderDB: INSERT outbox_event (OrderCancelled)
    OrderSvc->>OrderDB: COMMIT
    OrderOutbox->>Kafka: PUBLISH ReleaseInventory (per item)
    OrderOutbox->>Kafka: PUBLISH OrderCancelled

    Kafka->>InventorySvc: CONSUME ReleaseInventory
    InventorySvc->>InvDB: BEGIN TRANSACTION
    InventorySvc->>InvDB: RELEASE reservation
    InventorySvc->>InvDB: UPDATE inventory (available += qty)
    InventorySvc->>InvDB: COMMIT

    Kafka->>NotificationSvc: CONSUME OrderCancelled
    NotificationSvc->>NotificationSvc: LOG "Order cancelled notification"
```

## Key Design Decisions

### 1. Hexagonal Architecture
Each service follows hexagonal (ports & adapters) structure:
- `domain/`: Pure business logic, no framework dependencies
- `application/`: Use cases, orchestrates domain objects
- `adapters/in/web`: REST controllers (Spring MVC)
- `adapters/out/persistence`: JPA repositories
- `adapters/out/messaging`: Kafka consumers
- `config/`: Spring configuration

### 2. Event Versioning
All events carry `eventVersion` (currently 1). Schema evolution strategy:
- Add optional fields only
- Never remove/rename required fields
- New versions = new event type name (e.g., `OrderCreatedV2`)

### 3. Idempotency
- **API level**: `Idempotency-Key` header on POST /api/orders
- **Consumer level**: `processed_messages` table with unique constraint
- **Semantics**: At-least-once delivery, exactly-once processing

### 4. Correlation & Tracing
- `correlationId`: Same for all events in a saga instance (orderId)
- `aggregateId`: Identifies the aggregate (orderId)
- Propagated via Kafka headers and logs (MDC)

### 5. Failure Handling
| Failure Point | Handling |
|---------------|----------|
| DB commit fails | Transaction rolls back, no event published |
| Kafka publish fails | Outbox publisher retries (max 3), then dead letter |
| Consumer fails | Kafka redelivers (manual ack), idempotency prevents dup effects |
| Business rule violation | Compensation event published (e.g., ReleaseInventory) |

## Observability

### Metrics (Prometheus)
- `orders_total{status="CONFIRMED|CANCELLED"}`
- `outbox_events_pending_total`
- `outbox_events_published_total`
- `outbox_events_failed_total`
- `kafka_consumer_lag`
- `http_server_requests_seconds{uri="/api/orders"}`

### Health Checks
- `/actuator/health` - Liveness
- `/actuator/health/readiness` - Readiness (DB + Kafka connectivity)

### Logs
Structured JSON logs with correlation IDs:
```json
{
  "timestamp": "2024-01-15T10:30:00.123Z",
  "level": "INFO",
  "traceId": "abc123",
  "spanId": "def456",
  "logger": "OrderService",
  "message": "Order created",
  "orderId": "550e8400-e29b-41d4-a716-446655440000"
}
```

## Deployment Topology

```
┌─────────────────────────────────────────────────────────────┐
│                      Docker Network                         │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌────────────┐  │
│  │  Order   │  │Inventory │  │ Payment  │  │Notification│  │
│  │ Service  │  │ Service  │  │ Service  │  │  Consumer  │  │
│  │  :8081   │  │  :8082   │  │  :8083   │  │   :8084    │  │
│  └────┬─────┘  └────┬─────┘  └────┬─────┘  └─────┬──────┘  │
│       │             │             │             │          │
│  ┌────┴─────┐  ┌────┴─────┐  ┌────┴─────┐       │          │
│  │Order DB  │  │ Inv DB   │  │ Pay DB   │       │          │
│  │  :5432   │  │  :5433   │  │  :5434   │       │          │
│  └──────────┘  └──────────┘  └──────────┘       │          │
│       │             │             │             │          │
│       └─────────────┼─────────────┼─────────────┘          │
│                     │             │                        │
│              ┌──────┴──────┐      │                        │
│              │   Kafka     │◄─────┘                        │
│              │   :9092     │                               │
│              └─────────────┘                               │
│                     │                                      │
│              ┌──────┴──────┐                               │
│              │  Kafka UI   │                               │
│              │   :8080     │                               │
│              └─────────────┘                               │
│                     │                                      │
│              ┌──────┴──────┐                               │
│              │ Prometheus  │                               │
│              │   :9090     │                               │
│              └─────────────┘                               │
│                     │                                      │
│              ┌──────┴──────┐                               │
│              │  Grafana    │                               │
│              │   :3000     │                               │
│              └─────────────┘                               │
└─────────────────────────────────────────────────────────────┘
```

## Trade-offs Summary

| Decision | Trade-off |
|----------|-----------|
| Choreography over Orchestration | Simpler infrastructure, but implicit flow |
| Separate DBs per service | Strong isolation, but no cross-service transactions |
| Transactional Outbox | Reliable, but adds ~1s latency |
| At-least-once + Idempotency | Correct, but requires consumer deduplication |
| Spring Boot per service | Familiar, but more processes to manage |
| Kafka for events | Durable, ordered, but operational overhead |

## Future Evolution
- Add OpenTelemetry distributed tracing
- Implement saga timeout monitoring
- Add event schema registry (Apicurio/Confluent)
- Consider CDC for outbox publishing
- Add contract testing (Pact)
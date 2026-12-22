# Event-Driven Order Saga

> **Reliable order processing with event-driven choreography, transactional outbox, idempotent consumers and compensating actions.**

[![CI](https://github.com/example/event-driven-order-saga/actions/workflows/ci.yml/badge.svg)](https://github.com/example/event-driven-order-saga/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Java 21](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3.2-green.svg)](https://spring.io/projects/spring-boot)

## Architecture at a Glance

This POC demonstrates a **choreography-based saga** for order processing across three independent services:

```mermaid
C4Container
title Container Diagram - Event-Driven Order Saga
Container_Boundary(orderBoundary, "Order Service") {
    Container(orderApi, "Order API", "Spring Boot WebMVC", "REST endpoints")
    Container(orderApp, "Order Application", "Spring Boot", "Saga orchestration")
    Container(orderOutbox, "Outbox Publisher", "Spring Scheduler", "Publishes to Kafka")
    ContainerDb(orderDb, "Order DB", "PostgreSQL", "Orders + Outbox")
}
Container_Boundary(invBoundary, "Inventory Service") {
    Container(invApp, "Inventory App", "Spring Boot", "Reservation logic")
    Container(invOutbox, "Outbox Publisher", "Spring Scheduler", "Publishes to Kafka")
    ContainerDb(invDb, "Inventory DB", "PostgreSQL", "Stock + Reservations")
}
Container_Boundary(payBoundary, "Payment Service") {
    Container(payApp, "Payment App", "Spring Boot", "Payment processing")
    Container(payOutbox, "Outbox Publisher", "Spring Scheduler", "Publishes to Kafka")
    ContainerDb(payDb, "Payment DB", "PostgreSQL", "Payments + Outbox")
}
Container(kafka, "Apache Kafka", "Event Streaming", "Topics: order/inventory/payment events")
Rel(orderApi, orderApp, "Calls")
Rel(orderApp, orderDb, "JDBC")
Rel(orderApp, orderOutbox, "Writes events")
Rel(orderOutbox, kafka, "Produces")
Rel(kafka, invApp, "Consumes")
Rel(invApp, invDb, "JDBC")
Rel(invApp, invOutbox, "Writes events")
Rel(invOutbox, kafka, "Produces")
Rel(kafka, payApp, "Consumes")
Rel(payApp, payDb, "JDBC")
Rel(payApp, payOutbox, "Writes events")
Rel(payOutbox, kafka, "Produces")
Rel(kafka, orderApp, "Consumes results")
```

### Key Flows

**Success Path:**
```
POST /api/orders → OrderCreated → InventoryReserved → PaymentApproved → OrderConfirmed
```

**Failure - Out of Stock:**
```
POST /api/orders → OrderCreated → InventoryRejected → OrderCancelled
```

**Failure - Payment Declined (Compensation):**
```
POST /api/orders → OrderCreated → InventoryReserved → PaymentRejected → ReleaseInventory + OrderCancelled
```

## Quick Start

### Prerequisites
- **Java 21** (Eclipse Temurin recommended)
- **Maven 3.9+** (or use included wrapper `./mvnw`)
- **Docker & Docker Compose** (for Kafka, PostgreSQL, monitoring)
- **8GB RAM** minimum (4GB databases + 2GB Kafka + 2GB apps)

### 1. Clone and Build
```bash
git clone https://github.com/example/event-driven-order-saga.git
cd event-driven-order-saga
./mvnw -B clean verify
```

### 2. Start Infrastructure
```bash
docker compose up -d
```
This starts:
- **Kafka** (KRaft mode) on `localhost:9092`
- **PostgreSQL** for each service: `5432` (order), `5433` (inventory), `5434` (payment)
- **Kafka UI** on `http://localhost:8080`
- **Prometheus** on `http://localhost:9090`
- **Grafana** on `http://localhost:3000` (admin/admin)

### 3. Start Services (4 terminals)
```bash
# Terminal 1 - Order Service (port 8081)
cd order-service && ../mvnw spring-boot:run

# Terminal 2 - Inventory Service (port 8082)
cd inventory-service && ../mvnw spring-boot:run

# Terminal 3 - Payment Service (port 8083)
cd payment-service && ../mvnw spring-boot:run

# Terminal 4 - Notification Consumer (port 8084, optional)
cd notification-consumer && ../mvnw spring-boot:run
```

### 4. Run Demos
```bash
chmod +x scripts/demo.sh

# Happy path - order confirmed
./scripts/demo.sh success

# Out of stock - order cancelled
./scripts/demo.sh out-of-stock

# Payment declined - compensation triggers inventory release
./scripts/demo.sh payment-declined

# Idempotency - duplicate request returns same order
./scripts/demo.sh idempotency
```

## Try the Failure Demo

### 1. Successful Order
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-123" \
  -d '{
    "customerId": "customer-123",
    "items": [{"sku": "SKU-001", "quantity": 2, "unitPrice": 29.99}]
  }'
# Returns 202 Accepted with orderId
# Poll GET /api/orders/{orderId} until status=CONFIRMED
```

### 2. Out of Stock (SKU: OUT_OF_STOCK)
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "test", "items": [{"sku": "OUT_OF_STOCK", "quantity": 1, "unitPrice": 99.99}]}'
# Order goes to CANCELLED, InventoryRejected event published
```

### 3. Payment Declined (Customer: DECLINED)
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "DECLINED", "items": [{"sku": "SKU-002", "quantity": 1, "unitPrice": 49.99}]}'
# Inventory reserved, then PaymentRejected triggers ReleaseInventory compensation
```

### 4. Kafka Failure Simulation
```bash
# 1. Create order (note the orderId)
./scripts/demo.sh kafka-failure

# 2. Stop Kafka
docker stop saga-kafka

# 3. Wait 10s, restart Kafka
docker start saga-kafka

# 4. Order eventually completes via outbox retry
curl http://localhost:8081/api/orders/{orderId}
```

## Key Engineering Decisions

| Decision | Trade-off | ADR |
|----------|-----------|-----|
| **Choreography over Orchestration** | Loose coupling, no central coordinator; but implicit flow harder to trace | [ADR 001](docs/adr/001-choreography-vs-orchestration.md) |
| **Transactional Outbox** | Atomic DB+event commit, reliable delivery; but ~1s latency, at-least-once semantics | [ADR 002](docs/adr/002-outbox-vs-direct-publish.md) |
| **Separate Databases** | Strong service isolation; but no distributed transactions | - |
| **Idempotent Consumers** | Exactly-once processing semantics; but requires deduplication storage | - |

## Quality

### Tests
```bash
# Unit tests
./mvnw test

# Integration tests (Testcontainers)
./mvnw verify -Pintegration-tests
```

### Code Quality
```bash
# Checkstyle, PMD, SpotBugs
./mvnw verify -Pci
```

### Observability
- **Health**: `GET /actuator/health` (liveness), `GET /actuator/health/readiness` (readiness)
- **Metrics**: `GET /actuator/prometheus` (Prometheus format)
- **Tracing**: Correlation IDs propagated via Kafka headers and MDC logging
- **Dashboards**: Grafana at `http://localhost:3000` (pre-configured)

## API Reference

### Create Order
```http
POST /api/orders
Idempotency-Key: <optional-unique-key>
Content-Type: application/json

{
  "customerId": "customer-123",
  "items": [
    {"sku": "SKU-001", "quantity": 2, "unitPrice": 29.99}
  ]
}
```
**Response**: `202 Accepted`
```json
{
  "orderId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "PENDING",
  "customerId": "customer-123",
  "totalAmount": 59.98,
  "currency": "USD"
}
```
**Location Header**: `/api/orders/{orderId}`

### Get Order
```http
GET /api/orders/{orderId}
```
**Response**: `200 OK` with full order details including items and status history.

### List Orders by Customer
```http
GET /api/orders?customerId=customer-123
```

## Event Contracts

All events follow a common envelope:
```json
{
  "eventId": "uuid",
  "eventType": "OrderCreated",
  "eventVersion": 1,
  "occurredAt": "2024-01-15T10:30:00Z",
  "correlationId": "order-id",
  "aggregateId": "order-id",
  "payload": { ... }
}
```

See [contracts/](contracts/src/main/resources/contracts/) for JSON Schema definitions.

## What I Learned / Next Steps

### Decisions I'd Revisit
1. **Saga timeout handling**: No automatic expiration for stuck orders
2. **Event schema registry**: Would use Apicurio/Confluent Schema Registry in production
3. **Contract testing**: Add Pact tests between services
4. **Distributed tracing**: Integrate OpenTelemetry for end-to-end visibility

### Production Hardening
- [ ] Authentication/Authorization (OAuth2/JWT)
- [ ] Circuit breakers (Resilience4j)
- [ ] Kafka replication (3 brokers, min.insync.replicas=2)
- [ ] Schema registry with compatibility checks
- [ ] Saga timeout orchestrator
- [ ] Outbox cleanup/archival job
- [ ] Load testing with k6/Gatling

## Documentation

- [Architecture & Diagrams](docs/architecture.md)
- [ADR 001: Choreography vs Orchestration](docs/adr/001-choreography-vs-orchestration.md)
- [ADR 002: Outbox vs Direct Publish](docs/adr/002-outbox-vs-direct-publish.md)
- [Validation Report](docs/validation.md)
- [Português](README.pt-BR.md)

## License

MIT License - see [LICENSE](LICENSE) for details.
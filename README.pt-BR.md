# Event-Driven Order Saga (PT-BR)

> **Processamento confiável de pedidos com coreografia orientada a eventos, outbox transacional, consumidores idempotentes e ações compensatórias.**

## Visão Geral

Este POC demonstra um **saga baseada em coreografia** para processamento de pedidos através de três serviços independentes:

- **Order Service** (porta 8081): Gerencia ciclo de vida do pedido, publica `OrderCreated`
- **Inventory Service** (porta 8082): Reserva/libera estoque, publica `InventoryReserved`/`InventoryRejected`
- **Payment Service** (porta 8083): Processa pagamentos, publica `PaymentApproved`/`PaymentRejected`
- **Notification Consumer** (porta 8084, opcional): Consome eventos finais para notificações

### Fluxos Principais

**Sucesso:**
```
POST /api/orders → OrderCreated → InventoryReserved → PaymentApproved → OrderConfirmed
```

**Falha - Sem Estoque:**
```
POST /api/orders → OrderCreated → InventoryRejected → OrderCancelled
```

**Falha - Pagamento Recusado (Compensação):**
```
POST /api/orders → OrderCreated → InventoryReserved → PaymentRejected → ReleaseInventory + OrderCancelled
```

## Início Rápido

### Pré-requisitos
- **Java 21** (Eclipse Temurin recomendado)
- **Maven 3.9+** (ou use o wrapper `./mvnw`)
- **Docker & Docker Compose** (Kafka, PostgreSQL, monitoramento)
- **8GB RAM** mínimo (4GB bancos + 2GB Kafka + 2GB apps)

### 1. Clone e Build
```bash
git clone https://github.com/example/event-driven-order-saga.git
cd event-driven-order-saga
./mvnw -B clean verify
```

### 2. Suba a Infraestrutura
```bash
docker compose up -d
```
Inicia:
- **Kafka** (modo KRaft) em `localhost:9092`
- **PostgreSQL** por serviço: `5432` (order), `5433` (inventory), `5434` (payment)
- **Kafka UI** em `http://localhost:8080`
- **Prometheus** em `http://localhost:9090`
- **Grafana** em `http://localhost:3000` (admin/admin)

### 3. Inicie os Serviços (4 terminais)
```bash
# Terminal 1 - Order Service (porta 8081)
cd order-service && ../mvnw spring-boot:run

# Terminal 2 - Inventory Service (porta 8082)
cd inventory-service && ../mvnw spring-boot:run

# Terminal 3 - Payment Service (porta 8083)
cd payment-service && ../mvnw spring-boot:run

# Terminal 4 - Notification Consumer (porta 8084, opcional)
cd notification-consumer && ../mvnw spring-boot:run
```

### 4. Execute as Demos
```bash
chmod +x scripts/demo.sh

# Caminho feliz - pedido confirmado
./scripts/demo.sh success

# Sem estoque - pedido cancelado
./scripts/demo.sh out-of-stock

# Pagamento recusado - compensação libera estoque
./scripts/demo.sh payment-declined

# Idempotência - requisição duplicada retorna mesmo pedido
./scripts/demo.sh idempotency
```

## Demonstração de Falhas

### 1. Pedido com Sucesso
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-123" \
  -d '{
    "customerId": "customer-123",
    "items": [{"sku": "SKU-001", "quantity": 2, "unitPrice": 29.99}]
  }'
# Retorna 202 Accepted com orderId
# Faça polling GET /api/orders/{orderId} até status=CONFIRMED
```

### 2. Sem Estoque (SKU: OUT_OF_STOCK)
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "test", "items": [{"sku": "OUT_OF_STOCK", "quantity": 1, "unitPrice": 99.99}]}'
# Pedido vai para CANCELLED, evento InventoryRejected publicado
```

### 3. Pagamento Recusado (Customer: DECLINED)
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "DECLINED", "items": [{"sku": "SKU-002", "quantity": 1, "unitPrice": 49.99}]}'
# Estoque reservado, PaymentRejected dispara ReleaseInventory como compensação
```

### 4. Simulação de Falha no Kafka
```bash
# 1. Crie pedido (anote o orderId)
./scripts/demo.sh kafka-failure

# 2. Pare o Kafka
docker stop saga-kafka

# 3. Espere 10s, reinicie o Kafka
docker start saga-kafka

# 4. Pedido eventualmente completa via retry do outbox
curl http://localhost:8081/api/orders/{orderId}
```

## Decisões de Engenharia

| Decisão | Trade-off | ADR |
|---------|-----------|-----|
| **Coreografia sobre Orquestração** | Baixo acoplamento, sem coordenador central; mas fluxo implícito mais difícil de rastrear | [ADR 001](docs/adr/001-choreography-vs-orchestration.md) |
| **Outbox Transacional** | Commit atômico DB+evento, entrega confiável; mas ~1s latência, semântica at-least-once | [ADR 002](docs/adr/002-outbox-vs-direct-publish.md) |
| **Bancos Separados** | Forte isolamento de serviços; mas sem transações distribuídas | - |
| **Consumidores Idempotentes** | Semântica exactly-once no processamento; mas requer armazenamento de deduplicação | - |

## Qualidade

### Testes
```bash
# Testes unitários
./mvnw test

# Testes de integração (Testcontainers)
./mvnw verify -Pintegration-tests
```

### Qualidade de Código
```bash
# Checkstyle, PMD, SpotBugs
./mvnw verify -Pci
```

### Observabilidade
- **Health**: `GET /actuator/health` (liveness), `GET /actuator/health/readiness` (readiness)
- **Métricas**: `GET /actuator/prometheus` (formato Prometheus)
- **Tracing**: Correlation IDs propagados via headers Kafka e MDC logging
- **Dashboards**: Grafana em `http://localhost:3000` (pré-configurado)

## Referência da API

### Criar Pedido
```http
POST /api/orders
Idempotency-Key: <chave-única-opcional>
Content-Type: application/json

{
  "customerId": "customer-123",
  "items": [
    {"sku": "SKU-001", "quantity": 2, "unitPrice": 29.99}
  ]
}
```
**Resposta**: `202 Accepted`
```json
{
  "orderId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "PENDING",
  "customerId": "customer-123",
  "totalAmount": 59.98,
  "currency": "USD"
}
```
**Header Location**: `/api/orders/{orderId}`

### Buscar Pedido
```http
GET /api/orders/{orderId}
```
**Resposta**: `200 OK` com detalhes completos incluindo itens e histórico de status.

### Listar Pedidos por Cliente
```http
GET /api/orders?customerId=customer-123
```

## Contratos de Eventos

Todos os eventos seguem envelope comum:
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

Veja [contracts/](contracts/src/main/resources/contracts/) para definições JSON Schema.

## Próximos Passos / Lições Aprendidas

### Decisões a Revisitar
1. **Timeout do saga**: Sem expiração automática para pedidos travados
2. **Registry de schemas**: Usaria Apicurio/Confluent Schema Registry em produção
3. **Testes de contrato**: Adicionar testes Pact entre serviços
4. **Tracing distribuído**: Integrar OpenTelemetry para visibilidade ponta-a-ponta

### Hardening para Produção
- [ ] Autenticação/Autorização (OAuth2/JWT)
- [ ] Circuit breakers (Resilience4j)
- [ ] Replicação Kafka (3 brokers, min.insync.replicas=2)
- [ ] Schema registry com verificações de compatibilidade
- [ ] Orquestrador de timeout do saga
- [ ] Job de limpeza/arquivamento do outbox
- [ ] Testes de carga com k6/Gatling

## Documentação

- [Arquitetura e Diagramas](docs/architecture.md)
- [ADR 001: Coreografia vs Orquestração](docs/adr/001-choreography-vs-orchestration.md)
- [ADR 002: Outbox vs Publicação Direta](docs/adr/002-outbox-vs-direct-publish.md)
- [Relatório de Validação](docs/validation.md)
- [English](README.md)

## Licença

Licença MIT - veja [LICENSE](LICENSE) para detalhes.
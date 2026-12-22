package com.example.common.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class DomainEventTest {

    @Test
    void shouldCreateOrderCreatedEvent() {
        var payload = new OrderCreatedPayload("OrderCreated", "customer-123",
            java.util.List.of(new OrderCreatedPayload.OrderItem("SKU-001", 2)));

        var event = OrderCreatedEvent.create("corr-123", "order-456", payload);

        assertThat(event.getEventId()).isNotNull();
        assertThat(event.getEventType()).isEqualTo("OrderCreated");
        assertThat(event.getEventVersion()).isEqualTo(1);
        assertThat(event.getCorrelationId()).isEqualTo("corr-123");
        assertThat(event.getAggregateId()).isEqualTo("order-456");
        assertThat(event.getPayload()).isEqualTo(payload);
        assertThat(event.getOrderCreatedPayload()).isEqualTo(payload);
    }

    @Test
    void shouldRejectInvalidEventVersion() {
        var payload = new OrderCreatedPayload("OrderCreated", "customer-123",
            java.util.List.of(new OrderCreatedPayload.OrderItem("SKU-001", 2)));

        assertThatThrownBy(() -> new OrderCreatedEvent(
            UUID.randomUUID(), 999, Instant.now(), "corr", "agg", payload))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Unsupported event version");
    }

    @Test
    void shouldRejectPayloadTypeMismatch() {
        var wrongPayload = new InventoryReservedPayload("InventoryReserved", "order-1", "SKU-001", 5);

        assertThatThrownBy(() -> new OrderCreatedEvent(
            UUID.randomUUID(), 1, Instant.now(), "corr", "agg", wrongPayload))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Payload eventType mismatch");
    }

    @Test
    void shouldCreateInventoryReservedEvent() {
        var payload = new InventoryReservedPayload("InventoryReserved", "order-123", "SKU-001", 5);

        var event = InventoryReservedEvent.create("corr-123", "order-123", payload);

        assertThat(event.getEventType()).isEqualTo("InventoryReserved");
        assertThat(event.getInventoryReservedPayload().quantityReserved()).isEqualTo(5);
    }

    @Test
    void shouldCreatePaymentApprovedEvent() {
        var payload = new PaymentApprovedPayload("PaymentApproved", "order-123", "pay-456",
            java.math.BigDecimal.valueOf(99.99), "USD");

        var event = PaymentApprovedEvent.create("corr-123", "order-123", payload);

        assertThat(event.getEventType()).isEqualTo("PaymentApproved");
        assertThat(event.getPaymentApprovedPayload().amount()).isEqualByComparingTo("99.99");
    }

    @Test
    void shouldCreateReleaseInventoryEvent() {
        var payload = new ReleaseInventoryPayload("ReleaseInventory", "order-123", "SKU-001", 5);

        var event = ReleaseInventoryEvent.create("corr-123", "order-123", payload);

        assertThat(event.getEventType()).isEqualTo("ReleaseInventory");
        assertThat(event.getReleaseInventoryPayload().quantityToRelease()).isEqualTo(5);
    }

    @Test
    void shouldCreateOrderCancelledEvent() {
        var payload = new OrderCancelledPayload("OrderCancelled", "order-123", "customer-123", "Payment failed");

        var event = OrderCancelledEvent.create("corr-123", "order-123", payload);

        assertThat(event.getEventType()).isEqualTo("OrderCancelled");
        assertThat(event.getOrderCancelledPayload().reason()).isEqualTo("Payment failed");
    }
}
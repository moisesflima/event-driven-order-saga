package com.example.common.outbox;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class OutboxEventTest {

    @Test
    void shouldCreateOutboxEventWithDefaults() {
        var event = OutboxEvent.builder()
            .eventType("OrderCreated")
            .eventVersion(1)
            .payload("{}")
            .correlationId("corr-123")
            .aggregateId("order-456")
            .build();

        assertThat(event.getId()).isNotNull();
        assertThat(event.getEventType()).isEqualTo("OrderCreated");
        assertThat(event.getEventVersion()).isEqualTo(1);
        assertThat(event.getPayload()).isEqualTo("{}");
        assertThat(event.getCorrelationId()).isEqualTo("corr-123");
        assertThat(event.getAggregateId()).isEqualTo("order-456");
        assertThat(event.isPublished()).isFalse();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getRetryCount()).isEqualTo(0);
        assertThat(event.getLastError()).isNull();
    }

    @Test
    void shouldMarkAsPublished() {
        var event = OutboxEvent.builder()
            .eventType("OrderCreated")
            .eventVersion(1)
            .payload("{}")
            .build();

        var publishedAt = Instant.now();
        event.markAsPublished(publishedAt);

        assertThat(event.isPublished()).isTrue();
        assertThat(event.getPublishedAt()).isEqualTo(publishedAt);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void shouldMarkAsFailedAndIncrementRetry() {
        var event = OutboxEvent.builder()
            .eventType("OrderCreated")
            .eventVersion(1)
            .payload("{}")
            .build();

        event.markAsFailed("Connection timeout");

        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getLastError()).isEqualTo("Connection timeout");
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.isPublished()).isFalse();
    }

    @Test
    void shouldResetForRetry() {
        var event = OutboxEvent.builder()
            .eventType("OrderCreated")
            .eventVersion(1)
            .payload("{}")
            .build();

        event.markAsFailed("Connection timeout");
        event.resetForRetry();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getLastError()).isNull();
        assertThat(event.getRetryCount()).isEqualTo(1); // retry count not reset
    }

    @Test
    void shouldAllowCustomIdAndTimestamp() {
        var customId = UUID.randomUUID();
        var customTime = Instant.parse("2024-01-15T10:30:00Z");

        var event = OutboxEvent.builder()
            .id(customId)
            .eventType("TestEvent")
            .eventVersion(1)
            .payload("{}")
            .createdAt(customTime)
            .build();

        assertThat(event.getId()).isEqualTo(customId);
        assertThat(event.getCreatedAt()).isEqualTo(customTime);
    }
}
package com.example.common.idempotency;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ProcessedMessageTest {

    @Test
    void shouldCreateProcessedMessage() {
        var eventId = UUID.randomUUID();
        var message = new ProcessedMessage("order-service", eventId, "OrderCreated");

        assertThat(message.getId()).isNotNull();
        assertThat(message.getConsumerName()).isEqualTo("order-service");
        assertThat(message.getEventId()).isEqualTo(eventId);
        assertThat(message.getEventType()).isEqualTo("OrderCreated");
        assertThat(message.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldEqualBasedOnConsumerAndEventId() {
        var eventId = UUID.randomUUID();
        var msg1 = new ProcessedMessage("order-service", eventId, "OrderCreated");
        var msg2 = new ProcessedMessage("order-service", eventId, "OrderCreated");
        var msg3 = new ProcessedMessage("inventory-service", eventId, "OrderCreated");

        assertThat(msg1).isEqualTo(msg2);
        assertThat(msg1).hasSameHashCodeAs(msg2);
        assertThat(msg1).isNotEqualTo(msg3);
    }

    @Test
    void shouldHaveCorrectToString() {
        var eventId = UUID.randomUUID();
        var message = new ProcessedMessage("order-service", eventId, "OrderCreated");

        var toString = message.toString();

        assertThat(toString).contains("order-service");
        assertThat(toString).contains(eventId.toString());
        assertThat(toString).contains("OrderCreated");
    }
}
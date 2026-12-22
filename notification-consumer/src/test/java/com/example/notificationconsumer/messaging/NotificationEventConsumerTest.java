package com.example.notificationconsumer.messaging;

import com.example.common.event.DomainEvent;
import com.example.common.event.OrderCancelledEvent;
import com.example.common.event.OrderConfirmedEvent;
import com.example.common.idempotency.ProcessedMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventConsumerTest {

    @Mock
    private ProcessedMessageRepository processedMessageRepository;

    private NotificationEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new NotificationEventConsumer(processedMessageRepository);
    }

    @Test
    void shouldProcessOrderConfirmedEvent() {
        var orderId = UUID.randomUUID().toString();
        var payload = new com.example.common.event.OrderConfirmedPayload("OrderConfirmed", orderId, "customer-123");
        var event = OrderConfirmedEvent.create(orderId, orderId, payload);

        when(processedMessageRepository.findByConsumerNameAndEventId("notification-consumer", event.getEventId()))
            .thenReturn(Optional.empty());

        consumer.consume(event);

        verify(processedMessageRepository).save(any());
    }

    @Test
    void shouldProcessOrderCancelledEvent() {
        var orderId = UUID.randomUUID().toString();
        var payload = new com.example.common.event.OrderCancelledPayload("OrderCancelled", orderId, "customer-123", "Out of stock");
        var event = OrderCancelledEvent.create(orderId, orderId, payload);

        when(processedMessageRepository.findByConsumerNameAndEventId("notification-consumer", event.getEventId()))
            .thenReturn(Optional.empty());

        consumer.consume(event);

        verify(processedMessageRepository).save(any());
    }

    @Test
    void shouldIgnoreDuplicateEvent() {
        var orderId = UUID.randomUUID().toString();
        var payload = new com.example.common.event.OrderConfirmedPayload("OrderConfirmed", orderId, "customer-123");
        var event = OrderConfirmedEvent.create(orderId, orderId, payload);

        when(processedMessageRepository.findByConsumerNameAndEventId("notification-consumer", event.getEventId()))
            .thenReturn(Optional.of(new com.example.common.idempotency.ProcessedMessage("notification-consumer", event.getEventId(), "OrderConfirmed")));

        boolean result = consumer.consume(event);

        assertThat(result).isFalse();
        verify(processedMessageRepository, never()).save(any());
    }
}
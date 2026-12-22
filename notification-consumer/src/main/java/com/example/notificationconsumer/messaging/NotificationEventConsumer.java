package com.example.notificationconsumer.messaging;

import com.example.common.event.DomainEvent;
import com.example.common.event.OrderConfirmedEvent;
import com.example.common.event.OrderCancelledEvent;
import com.example.common.idempotency.AbstractIdempotentConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumes order confirmation and cancellation events for notifications.
 * This is a demo consumer that logs notifications (in real app, would send emails, push notifications, etc.)
 */
@Component
public class NotificationEventConsumer extends AbstractIdempotentConsumer<DomainEvent> {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventConsumer.class);

    public NotificationEventConsumer(com.example.common.idempotency.ProcessedMessageRepository processedMessageRepository) {
        super(processedMessageRepository);
    }

    @Override
    public String getConsumerName() {
        return "notification-consumer";
    }

    @Override
    protected void doConsume(DomainEvent event) {
        log.info("NOTIFICATION: Processing event {} for order {}", event.getEventType(), event.getAggregateId());

        switch (event.getEventType()) {
            case "OrderConfirmed" -> {
                OrderConfirmedEvent confirmedEvent = (OrderConfirmedEvent) event;
                var payload = confirmedEvent.getOrderConfirmedPayload();
                log.info("NOTIFICATION: Order {} confirmed for customer {}. Sending confirmation email...",
                    payload.orderId(), payload.customerId());
                // In real app: sendEmail(payload.customerId(), "Order Confirmed", "Your order " + payload.orderId() + " has been confirmed");
            }
            case "OrderCancelled" -> {
                OrderCancelledEvent cancelledEvent = (OrderCancelledEvent) event;
                var payload = cancelledEvent.getOrderCancelledPayload();
                log.info("NOTIFICATION: Order {} cancelled for customer {}. Reason: {}. Sending cancellation email...",
                    payload.orderId(), payload.customerId(), payload.reason());
                // In real app: sendEmail(payload.customerId(), "Order Cancelled", "Your order " + payload.orderId() + " was cancelled: " + payload.reason());
            }
            default -> log.debug("NOTIFICATION: No action for event type {}", event.getEventType());
        }
    }

    @KafkaListener(topics = "${spring.kafka.consumer.topics:domain-events}", groupId = "notification-consumer",
        containerFactory = "kafkaListenerContainerFactory")
    public void consume(@Payload DomainEvent event,
                        @Header("kafka_receivedTopic") String topic,
                        @Header("kafka_receivedPartition") int partition,
                        @Header("kafka_offset") long offset,
                        Acknowledgment ack) {
        try {
            boolean processed = consume(event);
            if (processed) {
                log.debug("NOTIFICATION: Event {} processed successfully", event.getEventId());
            } else {
                log.debug("NOTIFICATION: Duplicate event {} ignored", event.getEventId());
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("NOTIFICATION: Failed to process event {}: {}", event.getEventId(), e.getMessage(), e);
            throw e;
        }
    }
}
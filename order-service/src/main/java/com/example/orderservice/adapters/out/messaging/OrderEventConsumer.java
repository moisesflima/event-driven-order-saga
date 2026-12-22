package com.example.orderservice.adapters.out.messaging;

import com.example.common.event.DomainEvent;
import com.example.common.event.InventoryRejectedEvent;
import com.example.common.event.PaymentApprovedEvent;
import com.example.common.event.PaymentRejectedEvent;
import com.example.common.idempotency.AbstractIdempotentConsumer;
import com.example.orderservice.application.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumes events from other services and updates order state.
 * Uses idempotent consumption to handle duplicate deliveries.
 */
@Component
public class OrderEventConsumer extends AbstractIdempotentConsumer<DomainEvent> {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final OrderService orderService;

    public OrderEventConsumer(com.example.common.idempotency.ProcessedMessageRepository processedMessageRepository,
                              OrderService orderService) {
        super(processedMessageRepository);
        this.orderService = orderService;
    }

    @Override
    public String getConsumerName() {
        return "order-service";
    }

    @Override
    protected void doConsume(DomainEvent event) {
        log.info("Processing event {} for order {}", event.getEventType(), event.getAggregateId());

        switch (event.getEventType()) {
            case "InventoryReserved" -> {
                // InventoryReserved doesn't need action here, just logging
                log.info("Inventory reserved for order {}", event.getAggregateId());
            }
            case "InventoryRejected" -> {
                InventoryRejectedEvent rejectedEvent = (InventoryRejectedEvent) event;
                String reason = rejectedEvent.getInventoryRejectedPayload().reason();
                orderService.handleInventoryRejected(event.getAggregateId(), reason);
            }
            case "PaymentApproved" -> {
                PaymentApprovedEvent approvedEvent = (PaymentApprovedEvent) event;
                String paymentId = approvedEvent.getPaymentApprovedPayload().paymentId();
                java.math.BigDecimal amount = approvedEvent.getPaymentApprovedPayload().amount();
                orderService.handlePaymentApproved(event.getAggregateId(), paymentId, amount);
            }
            case "PaymentRejected" -> {
                PaymentRejectedEvent rejectedEvent = (PaymentRejectedEvent) event;
                String reason = rejectedEvent.getPaymentRejectedPayload().reason();
                orderService.handlePaymentRejected(event.getAggregateId(),
                    rejectedEvent.getPaymentRejectedPayload().paymentId(), reason);
            }
            default -> log.warn("Unknown event type: {}", event.getEventType());
        }
    }

    @KafkaListener(topics = "${spring.kafka.consumer.topics:domain-events}", groupId = "order-service",
        containerFactory = "kafkaListenerContainerFactory")
    public void consume(@Payload DomainEvent event,
                        @Header("kafka_receivedTopic") String topic,
                        @Header("kafka_receivedPartition") int partition,
                        @Header("kafka_offset") long offset,
                        Acknowledgment ack) {
        try {
            boolean processed = consume(event);
            if (processed) {
                log.debug("Event {} processed successfully", event.getEventId());
            } else {
                log.debug("Duplicate event {} ignored", event.getEventId());
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process event {}: {}", event.getEventId(), e.getMessage(), e);
            // Don't acknowledge - let Kafka redeliver
            throw e;
        }
    }
}
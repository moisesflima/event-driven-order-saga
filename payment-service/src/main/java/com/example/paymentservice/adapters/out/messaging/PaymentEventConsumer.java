package com.example.paymentservice.adapters.out.messaging;

import com.example.common.event.DomainEvent;
import com.example.common.event.InventoryReservedEvent;
import com.example.common.idempotency.AbstractIdempotentConsumer;
import com.example.paymentservice.application.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumes inventory events for payment processing.
 */
@Component
public class PaymentEventConsumer extends AbstractIdempotentConsumer<DomainEvent> {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

    private final PaymentService paymentService;

    public PaymentEventConsumer(com.example.common.idempotency.ProcessedMessageRepository processedMessageRepository,
                                PaymentService paymentService) {
        super(processedMessageRepository);
        this.paymentService = paymentService;
    }

    @Override
    public String getConsumerName() {
        return "payment-service";
    }

    @Override
    protected void doConsume(DomainEvent event) {
        log.info("Processing event {} for order {}", event.getEventType(), event.getAggregateId());

        switch (event.getEventType()) {
            case "InventoryReserved" -> {
                InventoryReservedEvent inventoryEvent = (InventoryReservedEvent) event;
                paymentService.handleInventoryReserved(inventoryEvent);
            }
            default -> log.warn("Unknown event type: {}", event.getEventType());
        }
    }

    @KafkaListener(topics = "${spring.kafka.consumer.topics:domain-events}", groupId = "payment-service",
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
            throw e;
        }
    }
}
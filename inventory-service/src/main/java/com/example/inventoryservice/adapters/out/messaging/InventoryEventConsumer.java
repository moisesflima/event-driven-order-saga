package com.example.inventoryservice.adapters.out.messaging;

import com.example.common.event.DomainEvent;
import com.example.common.event.OrderCreatedEvent;
import com.example.common.event.ReleaseInventoryEvent;
import com.example.common.idempotency.AbstractIdempotentConsumer;
import com.example.inventoryservice.application.InventoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumes order and compensation events for inventory management.
 */
@Component
public class InventoryEventConsumer extends AbstractIdempotentConsumer<DomainEvent> {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventConsumer.class);

    private final InventoryService inventoryService;

    public InventoryEventConsumer(com.example.common.idempotency.ProcessedMessageRepository processedMessageRepository,
                                  InventoryService inventoryService) {
        super(processedMessageRepository);
        this.inventoryService = inventoryService;
    }

    @Override
    public String getConsumerName() {
        return "inventory-service";
    }

    @Override
    protected void doConsume(DomainEvent event) {
        log.info("Processing event {} for order {}", event.getEventType(), event.getAggregateId());

        switch (event.getEventType()) {
            case "OrderCreated" -> {
                OrderCreatedEvent orderEvent = (OrderCreatedEvent) event;
                inventoryService.handleOrderCreated(orderEvent);
            }
            case "ReleaseInventory" -> {
                ReleaseInventoryEvent releaseEvent = (ReleaseInventoryEvent) event;
                inventoryService.handleReleaseInventory(releaseEvent);
            }
            default -> log.warn("Unknown event type: {}", event.getEventType());
        }
    }

    @KafkaListener(topics = "${spring.kafka.consumer.topics:domain-events}", groupId = "inventory-service",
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
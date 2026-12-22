package com.example.inventoryservice.config;

import com.example.common.outbox.OutboxPublisher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Configuration for inventory service including scheduled outbox publishing.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "outbox.publisher", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InventoryServiceConfig {

    private final OutboxPublisher outboxPublisher;

    public InventoryServiceConfig(OutboxPublisher outboxPublisher) {
        this.outboxPublisher = outboxPublisher;
    }

    @Scheduled(fixedDelayString = "${outbox.publisher.poll-interval-ms:1000}")
    public void publishPendingEvents() {
        try {
            outboxPublisher.publishPendingEvents();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(InventoryServiceConfig.class)
                .error("Error publishing outbox events: {}", e.getMessage(), e);
        }
    }

    @Scheduled(fixedDelay = 30000)
    public void retryFailedEvents() {
        try {
            outboxPublisher.retryFailedEvents();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(InventoryServiceConfig.class)
                .error("Error retrying failed outbox events: {}", e.getMessage(), e);
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void moveToDeadLetter() {
        try {
            outboxPublisher.moveToDeadLetter();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(InventoryServiceConfig.class)
                .error("Error moving events to dead letter: {}", e.getMessage(), e);
        }
    }
}
package com.example.inventoryservice.application;

import com.example.common.event.DomainEvent;
import com.example.common.event.InventoryReservedEvent;
import com.example.common.event.InventoryRejectedEvent;
import com.example.common.event.OrderCreatedEvent;
import com.example.common.event.ReleaseInventoryEvent;
import com.example.common.outbox.OutboxPublisher;
import com.example.inventoryservice.adapters.out.persistence.InventoryItemRepository;
import com.example.inventoryservice.adapters.out.persistence.InventoryReservationRepository;
import com.example.inventoryservice.domain.InventoryItem;
import com.example.inventoryservice.domain.InventoryReservation;
import com.example.inventoryservice.domain.ReservationStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Application service for inventory management.
 * Handles reservation and release of inventory for orders.
 */
@Service
@Transactional
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryItemRepository itemRepository;
    private final InventoryReservationRepository reservationRepository;
    private final OutboxPublisher outboxPublisher;

    public InventoryService(InventoryItemRepository itemRepository,
                            InventoryReservationRepository reservationRepository,
                            OutboxPublisher outboxPublisher) {
        this.itemRepository = itemRepository;
        this.reservationRepository = reservationRepository;
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * Handles OrderCreated event - attempts to reserve inventory for all items.
     */
    public void handleOrderCreated(OrderCreatedEvent event) {
        String orderId = event.getAggregateId();
        var payload = event.getOrderCreatedPayload();

        log.info("Processing order {} with {} items", orderId, payload.items().size());

        boolean allReserved = true;
        StringBuilder rejectionReasons = new StringBuilder();

        for (var item : payload.items()) {
            boolean reserved = reserveItem(orderId, item.sku(), item.quantity());
            if (!reserved) {
                allReserved = false;
                rejectionReasons.append("SKU ").append(item.sku()).append(" out of stock; ");
            }
        }

        if (allReserved) {
            // Publish InventoryReserved events for each item
            for (var item : payload.items()) {
                publishInventoryReserved(orderId, item.sku(), item.quantity());
            }
            log.info("All items reserved for order {}", orderId);
        } else {
            // Release any partial reservations
            releaseOrderReservations(orderId);
            // Publish InventoryRejected event
            String reason = rejectionReasons.toString();
            publishInventoryRejected(orderId, payload.items().get(0).sku(), payload.items().get(0).quantity(), reason);
            log.warn("Order {} rejected due to insufficient inventory: {}", orderId, reason);
        }
    }

    /**
     * Handles ReleaseInventory event - releases reserved inventory.
     */
    public void handleReleaseInventory(ReleaseInventoryEvent event) {
        String orderId = event.getAggregateId();
        var payload = event.getReleaseInventoryPayload();

        log.info("Releasing inventory for order {}, SKU {}, quantity {}", orderId, payload.sku(), payload.quantityToRelease());

        releaseItem(orderId, payload.sku(), payload.quantityToRelease());
    }

    /**
     * Reserves a single item for an order.
     * @return true if reservation succeeded, false otherwise
     */
    private boolean reserveItem(String orderId, String sku, int quantity) {
        // Check if already reserved (idempotency)
        if (reservationRepository.findByOrderIdAndSku(orderId, sku).isPresent()) {
            log.debug("Item {} already reserved for order {}", sku, orderId);
            return true;
        }

        InventoryItem item = itemRepository.findBySku(sku)
            .orElseThrow(() -> new NoSuchElementException("Inventory item not found: " + sku));

        boolean success = item.reserve(quantity);
        if (success) {
            itemRepository.save(item);
            InventoryReservation reservation = new InventoryReservation(orderId, sku, quantity);
            reservationRepository.save(reservation);
            log.debug("Reserved {} of {} for order {}", quantity, sku, orderId);
        }
        return success;
    }

    /**
     * Releases a single item reservation.
     */
    private void releaseItem(String orderId, String sku, int quantity) {
        InventoryItem item = itemRepository.findBySku(sku)
            .orElseThrow(() -> new NoSuchElementException("Inventory item not found: " + sku));

        Optional<InventoryReservation> reservationOpt = reservationRepository.findByOrderIdAndSku(orderId, sku);
        if (reservationOpt.isPresent()) {
            InventoryReservation reservation = reservationOpt.get();
            if (reservation.getStatus() == ReservationStatus.RESERVED) {
                item.release(quantity);
                itemRepository.save(item);
                reservation.release();
                reservationRepository.save(reservation);
                log.debug("Released {} of {} for order {}", quantity, sku, orderId);
            }
        }
    }

    /**
     * Releases all reservations for an order.
     */
    private void releaseOrderReservations(String orderId) {
        List<InventoryReservation> reservations = reservationRepository.findActiveByOrderId(orderId);
        for (InventoryReservation reservation : reservations) {
            releaseItem(orderId, reservation.getSku(), reservation.getQuantity());
        }
    }

    private void publishInventoryReserved(String orderId, String sku, int quantity) {
        var payload = new com.example.common.event.InventoryReservedPayload(
            InventoryReservedEvent.EVENT_TYPE,
            orderId,
            sku,
            quantity
        );

        InventoryReservedEvent event = InventoryReservedEvent.create(orderId, orderId, payload);
        outboxPublisher.publish(event);
    }

    private void publishInventoryRejected(String orderId, String sku, int quantity, String reason) {
        var payload = new com.example.common.event.InventoryRejectedPayload(
            InventoryRejectedEvent.EVENT_TYPE,
            orderId,
            sku,
            quantity,
            reason
        );

        InventoryRejectedEvent event = InventoryRejectedEvent.create(orderId, orderId, payload);
        outboxPublisher.publish(event);
    }

    /**
     * Gets inventory item by SKU.
     */
    @Transactional(readOnly = true)
    public InventoryItem getItem(String sku) {
        return itemRepository.findBySku(sku)
            .orElseThrow(() -> new NoSuchElementException("Inventory item not found: " + sku));
    }

    /**
     * Gets active reservations for an order.
     */
    @Transactional(readOnly = true)
    public List<InventoryReservation> getActiveReservations(String orderId) {
        return reservationRepository.findActiveByOrderId(orderId);
    }
}
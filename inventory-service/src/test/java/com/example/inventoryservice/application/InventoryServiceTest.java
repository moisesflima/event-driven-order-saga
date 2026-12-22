package com.example.inventoryservice.application;

import com.example.common.event.InventoryRejectedEvent;
import com.example.common.event.InventoryReservedEvent;
import com.example.common.event.OrderCreatedEvent;
import com.example.common.event.OrderCreatedPayload;
import com.example.common.event.ReleaseInventoryEvent;
import com.example.common.event.ReleaseInventoryPayload;
import com.example.common.outbox.OutboxPublisher;
import com.example.inventoryservice.adapters.out.persistence.InventoryItemRepository;
import com.example.inventoryservice.adapters.out.persistence.InventoryReservationRepository;
import com.example.inventoryservice.domain.InventoryItem;
import com.example.inventoryservice.domain.InventoryReservation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryItemRepository itemRepository;

    @Mock
    private InventoryReservationRepository reservationRepository;

    @Mock
    private OutboxPublisher outboxPublisher;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(itemRepository, reservationRepository, outboxPublisher);
    }

    @Test
    void shouldReserveAllItemsWhenStockAvailable() {
        var orderId = UUID.randomUUID().toString();
        var item1 = new InventoryItem("SKU-001", 100, "Widget A");
        var item2 = new InventoryItem("SKU-002", 50, "Widget B");

        when(itemRepository.findBySku("SKU-001")).thenReturn(Optional.of(item1));
        when(itemRepository.findBySku("SKU-002")).thenReturn(Optional.of(item2));
        when(reservationRepository.findByOrderIdAndSku(orderId, "SKU-001")).thenReturn(Optional.empty());
        when(reservationRepository.findByOrderIdAndSku(orderId, "SKU-002")).thenReturn(Optional.empty());

        var payload = new OrderCreatedPayload("OrderCreated", "customer-123",
            List.of(new OrderCreatedPayload.OrderItem("SKU-001", 2),
                    new OrderCreatedPayload.OrderItem("SKU-002", 1)));
        var event = OrderCreatedEvent.create(orderId, orderId, payload);

        inventoryService.handleOrderCreated(event);

        verify(itemRepository).save(item1);
        verify(itemRepository).save(item2);
        assertThat(item1.getAvailableQuantity()).isEqualTo(98);
        assertThat(item1.getReservedQuantity()).isEqualTo(2);
        assertThat(item2.getAvailableQuantity()).isEqualTo(49);
        assertThat(item2.getReservedQuantity()).isEqualTo(1);
        verify(outboxPublisher, times(2)).publish(any(InventoryReservedEvent.class));
    }

    @Test
    void shouldRejectOrderWhenItemOutOfStock() {
        var orderId = UUID.randomUUID().toString();
        var item1 = new InventoryItem("SKU-001", 100, "Widget A");
        var item2 = new InventoryItem("SKU-002", 0, "Widget B"); // Out of stock

        when(itemRepository.findBySku("SKU-001")).thenReturn(Optional.of(item1));
        when(itemRepository.findBySku("SKU-002")).thenReturn(Optional.of(item2));
        when(reservationRepository.findByOrderIdAndSku(orderId, "SKU-001")).thenReturn(Optional.empty());
        when(reservationRepository.findByOrderIdAndSku(orderId, "SKU-002")).thenReturn(Optional.empty());

        var payload = new OrderCreatedPayload("OrderCreated", "customer-123",
            List.of(new OrderCreatedPayload.OrderItem("SKU-001", 2),
                    new OrderCreatedPayload.OrderItem("SKU-002", 1)));
        var event = OrderCreatedEvent.create(orderId, orderId, payload);

        inventoryService.handleOrderCreated(event);

        // First item reserved, then released
        assertThat(item1.getAvailableQuantity()).isEqualTo(100); // Released back
        assertThat(item1.getReservedQuantity()).isEqualTo(0);
        // Second item never reserved
        assertThat(item2.getAvailableQuantity()).isEqualTo(0);

        verify(outboxPublisher).publish(any(InventoryRejectedEvent.class));
        verify(outboxPublisher, never()).publish(any(InventoryReservedEvent.class));
    }

    @Test
    void shouldReleaseInventoryOnCompensation() {
        var orderId = UUID.randomUUID().toString();
        var item = new InventoryItem("SKU-001", 90, "Widget A");
        item.reserve(10); // Was 100, now 90 available, 10 reserved

        var reservation = new InventoryReservation(orderId, "SKU-001", 10);

        when(itemRepository.findBySku("SKU-001")).thenReturn(Optional.of(item));
        when(reservationRepository.findByOrderIdAndSku(orderId, "SKU-001")).thenReturn(Optional.of(reservation));

        var payload = new ReleaseInventoryPayload("ReleaseInventory", orderId, "SKU-001", 10);
        var event = ReleaseInventoryEvent.create(orderId, orderId, payload);

        inventoryService.handleReleaseInventory(event);

        assertThat(item.getAvailableQuantity()).isEqualTo(100);
        assertThat(item.getReservedQuantity()).isEqualTo(0);
        assertThat(reservation.getStatus()).isEqualTo(com.example.inventoryservice.domain.ReservationStatus.RELEASED);
        verify(itemRepository).save(item);
        verify(reservationRepository).save(reservation);
    }

    @Test
    void shouldNotReserveIfAlreadyReserved() {
        var orderId = UUID.randomUUID().toString();
        var item = new InventoryItem("SKU-001", 100, "Widget A");
        var existingReservation = new InventoryReservation(orderId, "SKU-001", 5);

        when(itemRepository.findBySku("SKU-001")).thenReturn(Optional.of(item));
        when(reservationRepository.findByOrderIdAndSku(orderId, "SKU-001")).thenReturn(Optional.of(existingReservation));

        var payload = new OrderCreatedPayload("OrderCreated", "customer-123",
            List.of(new OrderCreatedPayload.OrderItem("SKU-001", 5)));
        var event = OrderCreatedEvent.create(orderId, orderId, payload);

        inventoryService.handleOrderCreated(event);

        // Should not modify inventory again
        assertThat(item.getAvailableQuantity()).isEqualTo(100);
        verify(itemRepository, never()).save(any());
    }
}
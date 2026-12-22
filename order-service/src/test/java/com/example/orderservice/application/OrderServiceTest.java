package com.example.orderservice.application;

import com.example.common.event.OrderCreatedEvent;
import com.example.common.event.OrderCancelledEvent;
import com.example.common.event.ReleaseInventoryEvent;
import com.example.common.outbox.OutboxPublisher;
import com.example.orderservice.adapters.out.persistence.OrderRepository;
import com.example.orderservice.domain.Order;
import com.example.orderservice.domain.OrderItem;
import com.example.orderservice.domain.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OutboxPublisher outboxPublisher;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, outboxPublisher);
    }

    @Test
    void shouldCreateOrderAndPublishEvent() {
        var items = List.of(new OrderService.OrderItemRequest("SKU-001", 2, BigDecimal.valueOf(29.99)));
        var savedOrder = Order.builder()
            .id(UUID.randomUUID())
            .customerId("customer-123")
            .totalAmount(BigDecimal.valueOf(59.98))
            .items(items.stream().map(i -> new OrderItem(i.sku(), i.quantity(), i.unitPrice())).toList())
            .build();

        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        Order result = orderService.createOrder("customer-123", items, "idem-key");

        assertThat(result.getCustomerId()).isEqualTo("customer-123");
        assertThat(result.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(result.getTotalAmount()).isEqualByComparingTo("59.98");

        verify(orderRepository).save(any(Order.class));
        verify(outboxPublisher).publish(any(OrderCreatedEvent.class));
    }

    @Test
    void shouldReturnExistingOrderForDuplicateIdempotencyKey() {
        var existingOrder = Order.builder()
            .id(UUID.randomUUID())
            .customerId("customer-123")
            .totalAmount(BigDecimal.valueOf(59.98))
            .status(OrderStatus.PENDING)
            .idempotencyKey("idem-key")
            .build();

        when(orderRepository.findByIdempotencyKey("idem-key")).thenReturn(Optional.of(existingOrder));

        Order result = orderService.createOrder("customer-123", List.of(), "idem-key");

        assertThat(result.getId()).isEqualTo(existingOrder.getId());
        verify(orderRepository, never()).save(any());
        verify(outboxPublisher, never()).publish(any());
    }

    @Test
    void shouldHandleInventoryReserved() {
        var orderId = UUID.randomUUID().toString();
        var order = Order.builder()
            .id(UUID.fromString(orderId))
            .customerId("customer-123")
            .status(OrderStatus.PENDING)
            .totalAmount(BigDecimal.valueOf(59.98))
            .build();

        when(orderRepository.findById(UUID.fromString(orderId))).thenReturn(Optional.of(order));

        orderService.handleInventoryReserved(orderId);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.STOCK_RESERVED);
        verify(orderRepository).save(order);
    }

    @Test
    void shouldHandleInventoryRejected() {
        var orderId = UUID.randomUUID().toString();
        var order = Order.builder()
            .id(UUID.fromString(orderId))
            .customerId("customer-123")
            .status(OrderStatus.PENDING)
            .totalAmount(BigDecimal.valueOf(59.98))
            .build();

        when(orderRepository.findById(UUID.fromString(orderId))).thenReturn(Optional.of(order));

        orderService.handleInventoryRejected(orderId, "Out of stock");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancellationReason()).contains("Out of stock");
        verify(orderRepository).save(order);
        verify(outboxPublisher).publish(any());
    }

    @Test
    void shouldHandlePaymentApproved() {
        var orderId = UUID.randomUUID().toString();
        var order = Order.builder()
            .id(UUID.fromString(orderId))
            .customerId("customer-123")
            .status(OrderStatus.STOCK_RESERVED)
            .totalAmount(BigDecimal.valueOf(59.98))
            .build();

        when(orderRepository.findById(UUID.fromString(orderId))).thenReturn(Optional.of(order));

        orderService.handlePaymentApproved(orderId, "pay-123", BigDecimal.valueOf(59.98));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getConfirmedAt()).isNotNull();
        verify(orderRepository).save(order);
    }

    @Test
    void shouldHandlePaymentRejectedWithCompensation() {
        var orderId = UUID.randomUUID().toString();
        var order = Order.builder()
            .id(UUID.fromString(orderId))
            .customerId("customer-123")
            .status(OrderStatus.STOCK_RESERVED)
            .totalAmount(BigDecimal.valueOf(59.98))
            .items(List.of(new OrderItem("SKU-001", 2, BigDecimal.valueOf(29.99))))
            .build();

        when(orderRepository.findById(UUID.fromString(orderId))).thenReturn(Optional.of(order));

        orderService.handlePaymentRejected(orderId, "pay-123", "Card declined");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancellationReason()).contains("Card declined");
        verify(orderRepository).save(order);

        // Should publish ReleaseInventory for each item
        verify(outboxPublisher, times(2)).publish(any()); // OrderCancelled + ReleaseInventory
    }
}
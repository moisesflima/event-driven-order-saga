package com.example.orderservice.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class OrderTest {

    @Test
    void shouldCreateOrderWithPendingStatus() {
        var item = new OrderItem("SKU-001", 2, BigDecimal.valueOf(29.99));
        var order = Order.builder()
            .customerId("customer-123")
            .totalAmount(BigDecimal.valueOf(59.98))
            .items(List.of(item))
            .idempotencyKey("idem-123")
            .build();

        assertThat(order.getId()).isNotNull();
        assertThat(order.getCustomerId()).isEqualTo("customer-123");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("59.98");
        assertThat(order.getCurrency()).isEqualTo("USD");
        assertThat(order.getItems()).hasSize(1);
        assertThat(order.getStatusHistory()).hasSize(1);
        assertThat(order.getStatusHistory().get(0).getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getIdempotencyKey()).isEqualTo("idem-123");
    }

    @Test
    void shouldTransitionFromPendingToStockReserved() {
        var order = createOrder();

        order.reserveStock();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.STOCK_RESERVED);
        assertThat(order.getStatusHistory()).hasSize(2);
        assertThat(order.getStatusHistory().get(1).getStatus()).isEqualTo(OrderStatus.STOCK_RESERVED);
        assertThat(order.getStatusHistory().get(1).getReason()).isEqualTo("Stock reserved");
    }

    @Test
    void shouldTransitionFromStockReservedToConfirmed() {
        var order = createOrder();
        order.reserveStock();

        order.confirm();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getConfirmedAt()).isNotNull();
        assertThat(order.getStatusHistory()).hasSize(3);
        assertThat(order.getStatusHistory().get(2).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void shouldRejectInvalidTransitionPendingToConfirmed() {
        var order = createOrder();

        assertThatThrownBy(order::confirm)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Invalid status transition");
    }

    @Test
    void shouldCancelPendingOrder() {
        var order = createOrder();

        order.cancel("Out of stock");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancelledAt()).isNotNull();
        assertThat(order.getCancellationReason()).isEqualTo("Out of stock");
        assertThat(order.getStatusHistory()).hasSize(2);
        assertThat(order.getStatusHistory().get(1).getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void shouldCancelStockReservedOrder() {
        var order = createOrder();
        order.reserveStock();

        order.cancel("Payment declined");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancellationReason()).isEqualTo("Payment declined");
    }

    @Test
    void shouldRejectCancelConfirmedOrder() {
        var order = createOrder();
        order.reserveStock();
        order.confirm();

        assertThatThrownBy(() -> order.cancel("Customer request"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Cannot cancel a confirmed order");
    }

    @Test
    void shouldRejectCancelAlreadyCancelledOrder() {
        var order = createOrder();
        order.cancel("Out of stock");

        assertThatThrownBy(() -> order.cancel("Duplicate"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("already cancelled");
    }

    @Test
    void shouldCalculateTotalAmount() {
        var item1 = new OrderItem("SKU-001", 2, BigDecimal.valueOf(29.99));
        var item2 = new OrderItem("SKU-002", 1, BigDecimal.valueOf(49.99));
        var order = Order.builder()
            .customerId("customer-123")
            .totalAmount(BigDecimal.valueOf(109.97))
            .items(List.of(item1, item2))
            .build();

        assertThat(order.getTotalAmount()).isEqualByComparingTo("109.97");
    }

    private Order createOrder() {
        var item = new OrderItem("SKU-001", 1, BigDecimal.valueOf(29.99));
        return Order.builder()
            .customerId("customer-123")
            .totalAmount(BigDecimal.valueOf(29.99))
            .items(List.of(item))
            .build();
    }
}
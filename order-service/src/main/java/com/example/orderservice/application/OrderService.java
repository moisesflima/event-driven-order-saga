package com.example.orderservice.application;

import com.example.common.event.DomainEvent;
import com.example.common.event.OrderCreatedEvent;
import com.example.common.event.OrderCreatedPayload;
import com.example.common.event.OrderCancelledPayload;
import com.example.common.event.OrderCancelledEvent;
import com.example.common.outbox.OutboxPublisher;
import com.example.orderservice.adapters.out.persistence.OrderRepository;
import com.example.orderservice.domain.Order;
import com.example.orderservice.domain.OrderItem;
import com.example.orderservice.domain.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Application service for order management.
 * Orchestrates the saga by publishing domain events to the outbox.
 */
@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OutboxPublisher outboxPublisher;

    public OrderService(OrderRepository orderRepository, OutboxPublisher outboxPublisher) {
        this.orderRepository = orderRepository;
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * Creates a new order and publishes OrderCreated event.
     * Returns the created order with PENDING status.
     */
    public Order createOrder(String customerId, List<OrderItemRequest> items, String idempotencyKey) {
        // Check idempotency
        if (idempotencyKey != null) {
            return orderRepository.findByIdempotencyKey(idempotencyKey)
                .orElseGet(() -> createNewOrder(customerId, items, idempotencyKey));
        }
        return createNewOrder(customerId, items, idempotencyKey);
    }

    private Order createNewOrder(String customerId, List<OrderItemRequest> items, String idempotencyKey) {
        // Calculate total amount (in real app, would fetch prices from catalog)
        BigDecimal totalAmount = items.stream()
            .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<OrderItem> orderItems = items.stream()
            .map(req -> new OrderItem(req.sku(), req.quantity(), req.unitPrice()))
            .toList();

        Order order = Order.builder()
            .customerId(customerId)
            .totalAmount(totalAmount)
            .currency("USD")
            .idempotencyKey(idempotencyKey)
            .items(orderItems)
            .build();

        Order savedOrder = orderRepository.save(order);

        // Publish OrderCreated event to outbox (same transaction)
        OrderCreatedPayload payload = new OrderCreatedPayload(
            OrderCreatedEvent.EVENT_TYPE,
            customerId,
            items.stream()
                .map(req -> new OrderCreatedPayload.OrderItem(req.sku(), req.quantity()))
                .toList()
        );

        OrderCreatedEvent event = OrderCreatedEvent.create(
            savedOrder.getId().toString(), // correlationId = orderId
            savedOrder.getId().toString(), // aggregateId = orderId
            payload
        );

        outboxPublisher.publish(event);

        log.info("Created order {} for customer {} with {} items, total {}",
            savedOrder.getId(), customerId, items.size(), totalAmount);

        return savedOrder;
    }

    /**
     * Handles InventoryReserved event - transitions order to STOCK_RESERVED.
     */
    public void handleInventoryReserved(String orderId) {
        Order order = findOrderById(orderId);
        order.reserveStock();
        orderRepository.save(order);
        log.info("Order {} stock reserved", orderId);
    }

    /**
     * Handles InventoryRejected event - cancels order.
     */
    public void handleInventoryRejected(String orderId, String reason) {
        Order order = findOrderById(orderId);
        order.cancel("Inventory rejected: " + reason);
        orderRepository.save(order);

        // Publish OrderCancelled event
        publishOrderCancelled(order, "Inventory rejected: " + reason);
        log.info("Order {} cancelled due to inventory rejection: {}", orderId, reason);
    }

    /**
     * Handles PaymentApproved event - confirms order.
     */
    public void handlePaymentApproved(String orderId, String paymentId, BigDecimal amount) {
        Order order = findOrderById(orderId);
        order.confirm();
        orderRepository.save(order);

        // Publish OrderConfirmed event (could be separate event class)
        log.info("Order {} confirmed with payment {}", orderId, paymentId);
    }

    /**
     * Handles PaymentRejected event - cancels order and triggers compensation.
     */
    public void handlePaymentRejected(String orderId, String paymentId, String reason) {
        Order order = findOrderById(orderId);
        order.cancel("Payment rejected: " + reason);
        orderRepository.save(order);

        // Publish ReleaseInventory compensation event
        publishReleaseInventory(order);

        // Publish OrderCancelled event
        publishOrderCancelled(order, "Payment rejected: " + reason);

        log.info("Order {} cancelled due to payment rejection: {}, compensation triggered", orderId, reason);
    }

    /**
     * Gets order by ID.
     */
    @Transactional(readOnly = true)
    public Order getOrder(String orderId) {
        return findOrderById(orderId);
    }

    /**
     * Gets orders by customer ID.
     */
    @Transactional(readOnly = true)
    public List<Order> getOrdersByCustomer(String customerId) {
        return orderRepository.findByCustomerId(customerId);
    }

    /**
     * Gets orders by status.
     */
    @Transactional(readOnly = true)
    public List<Order> getOrdersByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status);
    }

    private Order findOrderById(String orderId) {
        return orderRepository.findById(UUID.fromString(orderId))
            .orElseThrow(() -> new NoSuchElementException("Order not found: " + orderId));
    }

    private void publishReleaseInventory(Order order) {
        for (OrderItem item : order.getItems()) {
            com.example.common.event.ReleaseInventoryPayload payload = new com.example.common.event.ReleaseInventoryPayload(
                com.example.common.event.ReleaseInventoryEvent.EVENT_TYPE,
                order.getId().toString(),
                item.getSku(),
                item.getQuantity()
            );

            com.example.common.event.ReleaseInventoryEvent event = com.example.common.event.ReleaseInventoryEvent.create(
                order.getId().toString(),
                order.getId().toString(),
                payload
            );

            outboxPublisher.publish(event);
        }
    }

    private void publishOrderCancelled(Order order, String reason) {
        OrderCancelledPayload payload = new OrderCancelledPayload(
            OrderCancelledEvent.EVENT_TYPE,
            order.getId().toString(),
            order.getCustomerId(),
            reason
        );

        OrderCancelledEvent event = OrderCancelledEvent.create(
            order.getId().toString(),
            order.getId().toString(),
            payload
        );

        outboxPublisher.publish(event);
    }

    public record OrderItemRequest(String sku, int quantity, BigDecimal unitPrice) {}
}
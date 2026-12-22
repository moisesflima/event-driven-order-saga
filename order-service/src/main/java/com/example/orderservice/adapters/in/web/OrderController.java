package com.example.orderservice.adapters.in.web;

import com.example.common.event.OrderCreatedEvent;
import com.example.orderservice.application.OrderService;
import com.example.orderservice.domain.Order;
import com.example.orderservice.domain.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST controller for order management.
 */
@RestController
@RequestMapping("/api/orders")
@Validated
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * Creates a new order.
     * Returns 202 Accepted with order ID and Location header.
     */
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {

        log.info("Creating order for customer {} with {} items", request.customerId(), request.items().size());

        Order order = orderService.createOrder(
            request.customerId(),
            request.items().stream()
                .map(item -> new OrderService.OrderItemRequest(item.sku(), item.quantity(), item.unitPrice()))
                .toList(),
            idempotencyKey
        );

        OrderResponse response = new OrderResponse(
            order.getId().toString(),
            order.getStatus().name(),
            order.getCustomerId(),
            order.getTotalAmount(),
            order.getCurrency()
        );

        URI location = URI.create("/api/orders/" + order.getId());
        return ResponseEntity.accepted()
            .location(location)
            .body(response);
    }

    /**
     * Gets order by ID.
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<OrderDetailResponse> getOrder(@PathVariable @NotBlank String orderId) {
        Order order = orderService.getOrder(orderId);

        List<OrderItemResponse> items = order.getItems().stream()
            .map(item -> new OrderItemResponse(item.getSku(), item.getQuantity(), item.getUnitPrice(), item.getTotalPrice()))
            .toList();

        List<StatusHistoryResponse> history = order.getStatusHistory().stream()
            .map(h -> new StatusHistoryResponse(h.getStatus().name(), h.getReason(), h.getOccurredAt().toString()))
            .toList();

        OrderDetailResponse response = new OrderDetailResponse(
            order.getId().toString(),
            order.getCustomerId(),
            order.getStatus().name(),
            order.getTotalAmount(),
            order.getCurrency(),
            order.getCreatedAt().toString(),
            order.getUpdatedAt().toString(),
            order.getConfirmedAt() != null ? order.getConfirmedAt().toString() : null,
            order.getCancelledAt() != null ? order.getCancelledAt().toString() : null,
            order.getCancellationReason(),
            items,
            history
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Gets orders by customer ID.
     */
    @GetMapping
    public ResponseEntity<List<OrderResponse>> getOrdersByCustomer(@RequestParam @NotBlank String customerId) {
        List<Order> orders = orderService.getOrdersByCustomer(customerId);

        List<OrderResponse> response = orders.stream()
            .map(order -> new OrderResponse(
                order.getId().toString(),
                order.getStatus().name(),
                order.getCustomerId(),
                order.getTotalAmount(),
                order.getCurrency()
            ))
            .toList();

        return ResponseEntity.ok(response);
    }

    /**
     * Gets orders by status (admin/debug endpoint).
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<OrderResponse>> getOrdersByStatus(@PathVariable @NotNull OrderStatus status) {
        List<Order> orders = orderService.getOrdersByStatus(status);

        List<OrderResponse> response = orders.stream()
            .map(order -> new OrderResponse(
                order.getId().toString(),
                order.getStatus().name(),
                order.getCustomerId(),
                order.getTotalAmount(),
                order.getCurrency()
            ))
            .toList();

        return ResponseEntity.ok(response);
    }

    // Request/Response DTOs

    public record CreateOrderRequest(
        @NotBlank String customerId,
        @NotNull @Valid @Size(min = 1) List<OrderItemRequest> items
    ) {}

    public record OrderItemRequest(
        @NotBlank String sku,
        @NotNull int quantity,
        @NotNull BigDecimal unitPrice
    ) {}

    public record OrderResponse(
        String orderId,
        String status,
        String customerId,
        BigDecimal totalAmount,
        String currency
    ) {}

    public record OrderDetailResponse(
        String orderId,
        String customerId,
        String status,
        BigDecimal totalAmount,
        String currency,
        String createdAt,
        String updatedAt,
        String confirmedAt,
        String cancelledAt,
        String cancellationReason,
        List<OrderItemResponse> items,
        List<StatusHistoryResponse> statusHistory
    ) {}

    public record OrderItemResponse(
        String sku,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice
    ) {}

    public record StatusHistoryResponse(
        String status,
        String reason,
        String occurredAt
    ) {}
}
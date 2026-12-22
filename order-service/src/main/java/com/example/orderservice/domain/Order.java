package com.example.orderservice.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Order aggregate root.
 * Encapsulates order lifecycle and state transitions.
 */
@Entity
@Table(name = "orders", indexes = {
    @Index(name = "idx_order_customer", columnList = "customer_id"),
    @Index(name = "idx_order_status", columnList = "status"),
    @Index(name = "idx_order_created", columnList = "created_at")
})
public class Order {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @NotBlank
    @Column(name = "customer_id", nullable = false, length = 100)
    private String customerId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;

    @NotNull
    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "USD";

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC")
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("occurredAt ASC")
    private List<OrderStatusHistory> statusHistory = new ArrayList<>();

    protected Order() {
        // JPA required
    }

    private Order(Builder builder) {
        this.id = builder.id;
        this.customerId = builder.customerId;
        this.status = OrderStatus.PENDING;
        this.totalAmount = builder.totalAmount;
        this.currency = builder.currency;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.idempotencyKey = builder.idempotencyKey;
        this.items = new ArrayList<>(builder.items);
        this.statusHistory = new ArrayList<>();
        // Set back-references
        this.items.forEach(item -> item.setOrder(this));
        addStatusHistory(OrderStatus.PENDING, "Order created");
    }

    public UUID getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public List<OrderItem> getItems() {
        return new ArrayList<>(items);
    }

    public List<OrderStatusHistory> getStatusHistory() {
        return new ArrayList<>(statusHistory);
    }

    /**
     * Transitions order to STOCK_RESERVED status.
     * Valid transition: PENDING -> STOCK_RESERVED
     */
    public void reserveStock() {
        validateTransition(OrderStatus.PENDING, OrderStatus.STOCK_RESERVED);
        this.status = OrderStatus.STOCK_RESERVED;
        this.updatedAt = Instant.now();
        addStatusHistory(OrderStatus.STOCK_RESERVED, "Stock reserved");
    }

    /**
     * Transitions order to CONFIRMED status.
     * Valid transition: STOCK_RESERVED -> CONFIRMED
     */
    public void confirm() {
        validateTransition(OrderStatus.STOCK_RESERVED, OrderStatus.CONFIRMED);
        this.status = OrderStatus.CONFIRMED;
        this.updatedAt = Instant.now();
        this.confirmedAt = Instant.now();
        addStatusHistory(OrderStatus.CONFIRMED, "Payment approved, order confirmed");
    }

    /**
     * Transitions order to CANCELLED status.
     * Valid transitions: PENDING -> CANCELLED, STOCK_RESERVED -> CANCELLED
     */
    public void cancel(String reason) {
        if (status == OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Cannot cancel a confirmed order");
        }
        if (status == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Order is already cancelled");
        }
        this.status = OrderStatus.CANCELLED;
        this.updatedAt = Instant.now();
        this.cancelledAt = Instant.now();
        this.cancellationReason = reason;
        addStatusHistory(OrderStatus.CANCELLED, "Order cancelled: " + reason);
    }

    private void validateTransition(OrderStatus from, OrderStatus to) {
        if (this.status != from) {
            throw new IllegalStateException("Invalid status transition: cannot go from " + this.status + " to " + to);
        }
    }

    private void addStatusHistory(OrderStatus status, String reason) {
        OrderStatusHistory history = new OrderStatusHistory(this, status, reason);
        this.statusHistory.add(history);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private UUID id = UUID.randomUUID();
        private String customerId;
        private BigDecimal totalAmount;
        private String currency = "USD";
        private String idempotencyKey;
        private List<OrderItem> items = new ArrayList<>();

        public Builder id(UUID id) {
            this.id = id;
            return this;
        }

        public Builder customerId(String customerId) {
            this.customerId = customerId;
            return this;
        }

        public Builder totalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public Builder currency(String currency) {
            this.currency = currency;
            return this;
        }

        public Builder idempotencyKey(String idempotencyKey) {
            this.idempotencyKey = idempotencyKey;
            return this;
        }

        public Builder items(List<OrderItem> items) {
            this.items = new ArrayList<>(items);
            return this;
        }

        public Builder addItem(OrderItem item) {
            this.items.add(item);
            return this;
        }

        public Order build() {
            return new Order(this);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(id, order.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Order{" +
               "id=" + id +
               ", customerId='" + customerId + '\'' +
               ", status=" + status +
               ", totalAmount=" + totalAmount +
               ", currency='" + currency + '\'' +
               ", createdAt=" + createdAt +
               '}';
    }
}
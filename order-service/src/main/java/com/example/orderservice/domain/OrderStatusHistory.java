package com.example.orderservice.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;

/**
 * History of order status transitions for audit trail.
 */
@Entity
@Table(name = "order_status_history", indexes = {
    @Index(name = "idx_status_history_order", columnList = "order_id"),
    @Index(name = "idx_status_history_status", columnList = "status"),
    @Index(name = "idx_status_history_occurred", columnList = "occurred_at")
})
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "reason", length = 500)
    private String reason;

    @NotNull
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected OrderStatusHistory() {
        // JPA required
    }

    public OrderStatusHistory(Order order, OrderStatus status, String reason) {
        this.order = order;
        this.status = status;
        this.reason = reason;
        this.occurredAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderStatusHistory that = (OrderStatusHistory) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "OrderStatusHistory{" +
               "id=" + id +
               ", status=" + status +
               ", reason='" + reason + '\'' +
               ", occurredAt=" + occurredAt +
               '}';
    }
}
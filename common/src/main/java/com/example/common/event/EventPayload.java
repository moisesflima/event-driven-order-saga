package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Marker interface for event payloads with Jackson polymorphic serialization.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "eventType", visible = true)
@JsonSubTypes({
    @JsonSubTypes.Type(value = OrderCreatedPayload.class, name = "OrderCreated"),
    @JsonSubTypes.Type(value = InventoryReservedPayload.class, name = "InventoryReserved"),
    @JsonSubTypes.Type(value = InventoryRejectedPayload.class, name = "InventoryRejected"),
    @JsonSubTypes.Type(value = PaymentApprovedPayload.class, name = "PaymentApproved"),
    @JsonSubTypes.Type(value = PaymentRejectedPayload.class, name = "PaymentRejected"),
    @JsonSubTypes.Type(value = ReleaseInventoryPayload.class, name = "ReleaseInventory"),
    @JsonSubTypes.Type(value = OrderConfirmedPayload.class, name = "OrderConfirmed"),
    @JsonSubTypes.Type(value = OrderCancelledPayload.class, name = "OrderCancelled")
})
public interface EventPayload {

    String getEventType();

    @Valid
    @NotNull
    OrderCreatedPayload.OrderItem getOrderItem();
}
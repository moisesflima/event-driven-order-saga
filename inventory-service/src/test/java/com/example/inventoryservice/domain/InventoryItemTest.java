package com.example.inventoryservice.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class InventoryItemTest {

    @Test
    void shouldCreateInventoryItem() {
        var item = new InventoryItem("SKU-001", 100, "Test Widget");

        assertThat(item.getSku()).isEqualTo("SKU-001");
        assertThat(item.getAvailableQuantity()).isEqualTo(100);
        assertThat(item.getReservedQuantity()).isEqualTo(0);
        assertThat(item.getTotalQuantity()).isEqualTo(100);
    }

    @Test
    void shouldReserveQuantityWhenAvailable() {
        var item = new InventoryItem("SKU-001", 100, "Test Widget");

        boolean result = item.reserve(10);

        assertThat(result).isTrue();
        assertThat(item.getAvailableQuantity()).isEqualTo(90);
        assertThat(item.getReservedQuantity()).isEqualTo(10);
        assertThat(item.getTotalQuantity()).isEqualTo(100);
    }

    @Test
    void shouldFailReservationWhenInsufficientStock() {
        var item = new InventoryItem("SKU-001", 5, "Test Widget");

        boolean result = item.reserve(10);

        assertThat(result).isFalse();
        assertThat(item.getAvailableQuantity()).isEqualTo(5);
        assertThat(item.getReservedQuantity()).isEqualTo(0);
    }

    @Test
    void shouldReleaseReservedQuantity() {
        var item = new InventoryItem("SKU-001", 100, "Test Widget");
        item.reserve(10);

        item.release(5);

        assertThat(item.getAvailableQuantity()).isEqualTo(95);
        assertThat(item.getReservedQuantity()).isEqualTo(5);
    }

    @Test
    void shouldNotReleaseMoreThanReserved() {
        var item = new InventoryItem("SKU-001", 100, "Test Widget");
        item.reserve(10);

        item.release(15); // More than reserved

        assertThat(item.getAvailableQuantity()).isEqualTo(110); // All released
        assertThat(item.getReservedQuantity()).isEqualTo(0);
    }

    @Test
    void shouldAllowMultipleReservations() {
        var item = new InventoryItem("SKU-001", 100, "Test Widget");

        item.reserve(10);
        item.reserve(5);

        assertThat(item.getAvailableQuantity()).isEqualTo(85);
        assertThat(item.getReservedQuantity()).isEqualTo(15);
    }
}
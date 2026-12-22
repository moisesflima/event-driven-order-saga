package com.example.inventoryservice.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;

/**
 * Inventory item with available quantity.
 */
@Entity
@Table(name = "inventory_items", indexes = {
    @Index(name = "idx_inventory_sku", columnList = "sku", unique = true)
})
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @NotBlank
    @Column(name = "sku", nullable = false, length = 100, unique = true)
    private String sku;

    @NotNull
    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    @NotNull
    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity = 0;

    @Column(name = "description", length = 500)
    private String description;

    protected InventoryItem() {
        // JPA required
    }

    public InventoryItem(String sku, int availableQuantity, String description) {
        this.sku = sku;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = 0;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public String getDescription() {
        return description;
    }

    public int getTotalQuantity() {
        return availableQuantity + reservedQuantity;
    }

    /**
     * Reserves quantity if available.
     * @return true if reservation succeeded, false if insufficient stock
     */
    public boolean reserve(int quantity) {
        if (availableQuantity >= quantity) {
            this.availableQuantity -= quantity;
            this.reservedQuantity += quantity;
            return true;
        }
        return false;
    }

    /**
     * Releases reserved quantity back to available.
     */
    public void release(int quantity) {
        if (reservedQuantity >= quantity) {
            this.reservedQuantity -= quantity;
            this.availableQuantity += quantity;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InventoryItem that = (InventoryItem) o;
        return Objects.equals(sku, that.sku);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sku);
    }

    @Override
    public String toString() {
        return "InventoryItem{" +
               "sku='" + sku + '\'' +
               ", available=" + availableQuantity +
               ", reserved=" + reservedQuantity +
               '}';
    }
}
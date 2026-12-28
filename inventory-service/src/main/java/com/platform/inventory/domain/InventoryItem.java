package com.platform.inventory.domain;

import com.platform.common.web.ServiceException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Version
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InventoryItem() {
    }

    public InventoryItem(UUID productId, int availableQuantity) {
        this.productId = productId;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = 0;
        this.updatedAt = Instant.now();
    }

    public UUID getProductId() { return productId; }
    public int getAvailableQuantity() { return availableQuantity; }
    public int getReservedQuantity() { return reservedQuantity; }
    public long getVersion() { return version; }

    public void restock(int quantity) {
        this.availableQuantity += quantity;
        this.updatedAt = Instant.now();
    }

    public void reserve(int quantity) {
        if (this.availableQuantity < quantity) {
            throw ServiceException.conflict("Insufficient stock for product " + productId);
        }
        this.availableQuantity -= quantity;
        this.reservedQuantity += quantity;
        this.updatedAt = Instant.now();
    }

    public void commitReserved(int quantity) {
        this.reservedQuantity = Math.max(0, this.reservedQuantity - quantity);
        this.updatedAt = Instant.now();
    }

    public void releaseReserved(int quantity) {
        int toRelease = Math.min(this.reservedQuantity, quantity);
        this.reservedQuantity -= toRelease;
        this.availableQuantity += toRelease;
        this.updatedAt = Instant.now();
    }
}

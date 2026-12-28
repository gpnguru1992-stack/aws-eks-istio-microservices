package com.platform.inventory.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record RestockRequest(@Min(1) int quantity) {
    }

    public record ReserveLine(@NotNull UUID productId, @Min(1) int quantity) {
    }

    public record ReserveRequest(@NotNull UUID orderId, @NotEmpty List<@Valid ReserveLine> items) {
    }

    public record InventoryResponse(UUID productId, int availableQuantity, int reservedQuantity) {
    }
}

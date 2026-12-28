package com.platform.product.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record CreateProductRequest(
            @NotBlank @Size(max = 64) String sku,
            @NotBlank @Size(max = 160) String name,
            @Size(max = 1000) String description,
            @NotBlank @Size(max = 80) String category,
            @NotNull @DecimalMin("0.01") BigDecimal price,
            @NotBlank @Size(min = 3, max = 3) String currency
    ) {
    }

    public record ProductResponse(
            UUID id,
            String sku,
            String name,
            String description,
            String category,
            BigDecimal price,
            String currency,
            boolean active
    ) implements Serializable {
    }
}

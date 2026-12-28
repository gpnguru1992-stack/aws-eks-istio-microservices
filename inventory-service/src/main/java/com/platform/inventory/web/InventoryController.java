package com.platform.inventory.web;

import com.platform.common.security.BearerTokenResolver;
import com.platform.common.security.JwtTokenProvider;
import com.platform.inventory.service.InventoryService;
import com.platform.inventory.web.InventoryDtos.InventoryResponse;
import com.platform.inventory.web.InventoryDtos.ReserveRequest;
import com.platform.inventory.web.InventoryDtos.RestockRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;
    private final JwtTokenProvider jwtTokenProvider;

    public InventoryController(InventoryService inventoryService, JwtTokenProvider jwtTokenProvider) {
        this.inventoryService = inventoryService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @GetMapping("/{productId}")
    public InventoryResponse get(@PathVariable UUID productId) {
        return inventoryService.getByProductId(productId);
    }

    @PostMapping("/{productId}/restock")
    public InventoryResponse restock(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID productId,
            @Valid @RequestBody RestockRequest request
    ) {
        BearerTokenResolver.requireAdmin(authorization, jwtTokenProvider);
        return inventoryService.restock(productId, request.quantity());
    }

    @PostMapping("/reserve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reserve(@Valid @RequestBody ReserveRequest request) {
        inventoryService.reserve(request);
    }

    @PostMapping("/release/{orderId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable UUID orderId) {
        inventoryService.release(orderId);
    }
}

package com.platform.order.client;

import com.platform.common.web.ServiceException;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Component
public class DownstreamClients {

    private static final Logger log = LoggerFactory.getLogger(DownstreamClients.class);

    public record ProductSummary(UUID id, String name, BigDecimal price, String currency, boolean active) {
    }

    public record ReserveLine(UUID productId, int quantity) {
    }

    public record ReserveRequest(UUID orderId, List<ReserveLine> items) {
    }

    private final RestClient productRestClient;
    private final RestClient inventoryRestClient;

    public DownstreamClients(
            @Qualifier("productRestClient") RestClient productRestClient,
            @Qualifier("inventoryRestClient") RestClient inventoryRestClient
    ) {
        this.productRestClient = productRestClient;
        this.inventoryRestClient = inventoryRestClient;
    }

    @CircuitBreaker(name = "productService", fallbackMethod = "productFallback")
    @Bulkhead(name = "productService")
    @Retry(name = "productService")
    public ProductSummary getProduct(UUID productId) {
        try {
            return productRestClient.get()
                    .uri("/api/v1/products/{id}", productId)
                    .retrieve()
                    .body(ProductSummary.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw ServiceException.notFound("Product not found: " + productId);
        }
    }

    @CircuitBreaker(name = "inventoryService", fallbackMethod = "reserveFallback")
    @Bulkhead(name = "inventoryService")
    public void reserveInventory(ReserveRequest request) {
        try {
            inventoryRestClient.post()
                    .uri("/internal/v1/inventory/reserve")
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ex) {
            throw ServiceException.notFound("Inventory record not found for requested product");
        } catch (HttpClientErrorException.Conflict ex) {
            throw ServiceException.conflict("Insufficient inventory to fulfill order");
        }
    }

    @CircuitBreaker(name = "inventoryService")
    @Bulkhead(name = "inventoryService")
    @Retry(name = "inventoryService")
    public void releaseInventory(UUID orderId) {
        inventoryRestClient.post()
                .uri("/internal/v1/inventory/release/{orderId}", orderId)
                .retrieve()
                .toBodilessEntity();
    }

    @SuppressWarnings("unused")
    private ProductSummary productFallback(UUID productId, Throwable ex) {
        if (ex instanceof ServiceException se) {
            throw se;
        }
        log.error("Product service circuit/bulkhead fallback for product {}", productId, ex);
        throw new ServiceException(HttpStatus.SERVICE_UNAVAILABLE, "Product catalog temporarily unavailable");
    }

    @SuppressWarnings("unused")
    private void reserveFallback(ReserveRequest request, Throwable ex) {
        if (ex instanceof ServiceException se) {
            throw se;
        }
        log.error("Inventory service circuit/bulkhead fallback for order {}", request.orderId(), ex);
        throw new ServiceException(HttpStatus.SERVICE_UNAVAILABLE, "Inventory service temporarily unavailable");
    }
}

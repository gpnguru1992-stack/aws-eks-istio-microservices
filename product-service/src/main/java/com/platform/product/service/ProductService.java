package com.platform.product.service;

import com.platform.common.web.ServiceException;
import com.platform.product.domain.Product;
import com.platform.product.repository.ProductRepository;
import com.platform.product.web.ProductDtos.CreateProductRequest;
import com.platform.product.web.ProductDtos.ProductResponse;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> list(String category, String query, Pageable pageable) {
        boolean hasCategory = category != null && !category.isBlank();
        boolean hasQuery = query != null && !query.isBlank();
        Page<Product> page;
        if (hasCategory && hasQuery) {
            page = repository.findByActiveTrueAndCategoryIgnoreCaseAndNameContainingIgnoreCase(
                    category.trim(), query.trim(), pageable
            );
        } else if (hasCategory) {
            page = repository.findByActiveTrueAndCategoryIgnoreCase(category.trim(), pageable);
        } else if (hasQuery) {
            page = repository.findByActiveTrueAndNameContainingIgnoreCase(query.trim(), pageable);
        } else {
            page = repository.findByActiveTrue(pageable);
        }
        return page.map(ProductService::toResponse);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "products", key = "#id")
    public ProductResponse getById(UUID id) {
        Product product = repository.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> ServiceException.notFound("Product not found: " + id));
        return toResponse(product);
    }

    @Transactional
    @CacheEvict(value = "products", allEntries = true)
    public ProductResponse create(CreateProductRequest request) {
        String normalizedSku = request.sku().trim().toUpperCase();
        if (repository.existsBySkuIgnoreCase(normalizedSku)) {
            throw ServiceException.conflict("SKU already exists: " + normalizedSku);
        }
        Product saved = repository.save(new Product(
                UUID.randomUUID(),
                normalizedSku,
                request.name().trim(),
                request.description(),
                request.category().trim(),
                request.price(),
                request.currency().trim().toUpperCase()
        ));
        return toResponse(saved);
    }

    @Transactional
    @CacheEvict(value = "products", key = "#id")
    public void deactivate(UUID id) {
        Product product = repository.findById(id)
                .orElseThrow(() -> ServiceException.notFound("Product not found: " + id));
        product.deactivate();
        repository.save(product);
    }

    private static ProductResponse toResponse(Product p) {
        return new ProductResponse(
                p.getId(), p.getSku(), p.getName(), p.getDescription(),
                p.getCategory(), p.getPrice(), p.getCurrency(), p.isActive()
        );
    }
}

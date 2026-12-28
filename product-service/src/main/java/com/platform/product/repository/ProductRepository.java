package com.platform.product.repository;

import com.platform.product.domain.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    boolean existsBySkuIgnoreCase(String sku);
    Page<Product> findByActiveTrue(Pageable pageable);
    Page<Product> findByActiveTrueAndCategoryIgnoreCase(String category, Pageable pageable);
    Page<Product> findByActiveTrueAndNameContainingIgnoreCase(String query, Pageable pageable);
    Page<Product> findByActiveTrueAndCategoryIgnoreCaseAndNameContainingIgnoreCase(String category, String query, Pageable pageable);
}

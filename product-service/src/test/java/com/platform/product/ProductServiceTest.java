package com.platform.product;

import com.platform.product.service.ProductService;
import com.platform.product.web.ProductDtos.CreateProductRequest;
import com.platform.product.web.ProductDtos.ProductResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:productdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.cache.type=simple",
        "app.jwt.secret=test-secret-key-with-at-least-32-characters-length"
})
class ProductServiceTest {

    @Autowired
    private ProductService productService;

    @Test
    void createsSearchesAndDeactivatesProduct() {
        ProductResponse created = productService.create(new CreateProductRequest(
                "SKU-100", "Istio Mesh Guide", "Production handbook", "Books",
                new BigDecimal("49.99"), "USD"
        ));
        assertThat(created.sku()).isEqualTo("SKU-100");

        var page = productService.list("Books", "Istio", PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(1);

        productService.deactivate(created.id());
        assertThat(productService.list("Books", "Istio", PageRequest.of(0, 10)).getContent()).isEmpty();
    }
}

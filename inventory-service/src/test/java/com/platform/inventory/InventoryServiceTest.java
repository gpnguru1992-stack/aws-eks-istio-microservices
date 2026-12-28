package com.platform.inventory;

import com.platform.inventory.service.InventoryService;
import com.platform.inventory.web.InventoryDtos.InventoryResponse;
import com.platform.inventory.web.InventoryDtos.ReserveLine;
import com.platform.inventory.web.InventoryDtos.ReserveRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:invdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.kafka.listener.auto-startup=false",
        "app.jwt.secret=test-secret-key-with-at-least-32-characters-length"
})
class InventoryServiceTest {

    @Autowired
    private InventoryService inventoryService;

    @Test
    void reservesAndReleasesIdempotently() {
        UUID productId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        inventoryService.restock(productId, 10);

        inventoryService.reserve(new ReserveRequest(orderId, List.of(new ReserveLine(productId, 4))));
        // Idempotent replay
        inventoryService.reserve(new ReserveRequest(orderId, List.of(new ReserveLine(productId, 4))));

        InventoryResponse reserved = inventoryService.getByProductId(productId);
        assertThat(reserved.availableQuantity()).isEqualTo(6);
        assertThat(reserved.reservedQuantity()).isEqualTo(4);

        inventoryService.release(orderId);
        InventoryResponse released = inventoryService.getByProductId(productId);
        assertThat(released.availableQuantity()).isEqualTo(10);
        assertThat(released.reservedQuantity()).isEqualTo(0);
    }
}

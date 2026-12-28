package com.platform.order;

import com.platform.order.client.DownstreamClients;
import com.platform.order.client.DownstreamClients.ProductSummary;
import com.platform.order.repository.OutboxEventRepository;
import com.platform.order.service.OrderService;
import com.platform.order.web.OrderDtos.CreateOrderItem;
import com.platform.order.web.OrderDtos.CreateOrderRequest;
import com.platform.order.web.OrderDtos.OrderResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:orderdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.kafka.listener.auto-startup=false",
        "spring.task.scheduling.enabled=false",
        "app.jwt.secret=test-secret-key-with-at-least-32-characters-length"
})
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @MockitoBean
    private DownstreamClients clients;

    @Test
    void createsOrderWithOutboxAndEnforcesIdempotency() {
        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        when(clients.getProduct(productId)).thenReturn(
                new ProductSummary(productId, "EKS Node Kit", new BigDecimal("250.00"), "USD", true)
        );
        doNothing().when(clients).reserveInventory(any());

        CreateOrderRequest req = new CreateOrderRequest(List.of(new CreateOrderItem(productId, 2)));
        OrderResponse first = orderService.createOrder(customerId, "idem-key-1", req);
        OrderResponse replay = orderService.createOrder(customerId, "idem-key-1", req);

        assertThat(first.id()).isEqualTo(replay.id());
        assertThat(first.totalAmount()).isEqualByComparingTo("500.00");
        assertThat(outboxRepository.findTop50ByPublishedFalseOrderByCreatedAtAsc()).hasSize(1);
        verify(clients, times(1)).reserveInventory(any());
    }
}

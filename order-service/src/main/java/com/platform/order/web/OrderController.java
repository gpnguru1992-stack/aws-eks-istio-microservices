package com.platform.order.web;

import com.platform.common.security.BearerTokenResolver;
import com.platform.common.security.BearerTokenResolver.Principal;
import com.platform.common.security.JwtTokenProvider;
import com.platform.order.service.OrderService;
import com.platform.order.web.OrderDtos.CreateOrderRequest;
import com.platform.order.web.OrderDtos.OrderResponse;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;
    private final JwtTokenProvider jwtTokenProvider;

    public OrderController(OrderService orderService, JwtTokenProvider jwtTokenProvider) {
        this.orderService = orderService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        Principal principal = BearerTokenResolver.requirePrincipal(authorization, jwtTokenProvider);
        return orderService.createOrder(principal.userId(), idempotencyKey, request);
    }

    @GetMapping
    public List<OrderResponse> listMine(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization
    ) {
        Principal principal = BearerTokenResolver.requirePrincipal(authorization, jwtTokenProvider);
        return orderService.listForCustomer(principal.userId());
    }

    @GetMapping("/{orderId}")
    public OrderResponse getById(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID orderId
    ) {
        Principal principal = BearerTokenResolver.requirePrincipal(authorization, jwtTokenProvider);
        return orderService.getById(orderId, principal);
    }
}

package com.platform.notification.web;

import com.platform.common.security.BearerTokenResolver;
import com.platform.common.security.BearerTokenResolver.Principal;
import com.platform.common.security.JwtTokenProvider;
import com.platform.notification.domain.NotificationRecord;
import com.platform.notification.service.NotificationService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    public record NotificationResponse(
            UUID id,
            UUID orderId,
            String channel,
            String message,
            String status,
            Instant createdAt
    ) {
    }

    private final NotificationService notificationService;
    private final JwtTokenProvider jwtTokenProvider;

    public NotificationController(NotificationService notificationService, JwtTokenProvider jwtTokenProvider) {
        this.notificationService = notificationService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @GetMapping
    public List<NotificationResponse> listMine(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization
    ) {
        Principal principal = BearerTokenResolver.requirePrincipal(authorization, jwtTokenProvider);
        return notificationService.listForCustomer(principal.userId()).stream()
                .map(n -> new NotificationResponse(
                        n.getId(), n.getOrderId(), n.getChannel(), n.getMessage(), n.getStatus(), n.getCreatedAt()
                ))
                .toList();
    }
}

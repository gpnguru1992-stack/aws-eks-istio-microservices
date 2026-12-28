package com.platform.common.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    @Test
    void generatesAndParsesValidToken() {
        JwtTokenProvider provider = new JwtTokenProvider(
                "test-secret-key-with-at-least-32-characters-length",
                "eks-commerce-auth",
                3600
        );
        UUID userId = UUID.randomUUID();
        String token = provider.generateAccessToken(userId, "alice@example.com", List.of("ROLE_USER"));

        Claims claims = provider.parseClaims(token);
        assertThat(claims.getSubject()).isEqualTo(userId.toString());
        assertThat(claims.get("email", String.class)).isEqualTo("alice@example.com");
        assertThat(claims.getIssuer()).isEqualTo("eks-commerce-auth");
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtTokenProvider("short", "issuer", 3600))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

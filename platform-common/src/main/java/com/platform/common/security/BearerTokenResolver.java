package com.platform.common.security;

import com.platform.common.web.ServiceException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import java.util.List;
import java.util.UUID;

public final class BearerTokenResolver {

    private BearerTokenResolver() {
    }

    public record Principal(UUID userId, String email, List<String> roles) {
        public boolean isAdmin() {
            return roles != null && roles.contains("ROLE_ADMIN");
        }
    }

    public static Principal requirePrincipal(String authorizationHeader, JwtTokenProvider jwtTokenProvider) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw ServiceException.unauthorized("Missing or invalid Authorization header");
        }
        String token = authorizationHeader.substring(7).trim();
        if (token.isEmpty()) {
            throw ServiceException.unauthorized("Empty Bearer token");
        }
        try {
            Claims claims = jwtTokenProvider.parseClaims(token);
            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            return new Principal(userId, email, roles == null ? List.of() : roles);
        } catch (JwtException | IllegalArgumentException ex) {
            throw ServiceException.unauthorized("Invalid or expired access token");
        }
    }

    public static Principal requireAdmin(String authorizationHeader, JwtTokenProvider jwtTokenProvider) {
        Principal principal = requirePrincipal(authorizationHeader, jwtTokenProvider);
        if (!principal.isAdmin()) {
            throw ServiceException.forbidden("Administrator role required");
        }
        return principal;
    }
}

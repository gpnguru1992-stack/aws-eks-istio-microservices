package com.platform.auth.service;

import com.platform.auth.domain.RefreshToken;
import com.platform.auth.domain.UserAccount;
import com.platform.auth.repository.RefreshTokenRepository;
import com.platform.auth.repository.UserAccountRepository;
import com.platform.auth.web.AuthDtos.AuthResponse;
import com.platform.auth.web.AuthDtos.LoginRequest;
import com.platform.auth.web.AuthDtos.RefreshRequest;
import com.platform.auth.web.AuthDtos.RegisterRequest;
import com.platform.auth.web.AuthDtos.UserProfile;
import com.platform.common.security.JwtTokenProvider;
import com.platform.common.web.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserAccountRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final long refreshTokenTtlSeconds;

    public AuthService(
            UserAccountRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            @Value("${app.jwt.refresh-token-ttl-seconds:604800}") long refreshTokenTtlSeconds
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenTtlSeconds = refreshTokenTtlSeconds;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ServiceException.badRequest("Password must not exceed 72 UTF-8 bytes");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ServiceException.conflict("An account with this email already exists");
        }
        UserAccount user = userRepository.save(new UserAccount(
                UUID.randomUUID(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                "ROLE_USER"
        ));
        log.info("Registered user account {}", user.getId());
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        UserAccount user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> ServiceException.unauthorized("Invalid email or password"));
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ServiceException.unauthorized("Invalid email or password");
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String hash = sha256(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> ServiceException.unauthorized("Invalid refresh token"));
        int updated = refreshTokenRepository.revokeIfActive(existing.getId(), Instant.now());
        if (updated == 0) {
            throw ServiceException.unauthorized("Refresh token expired or already used");
        }
        UserAccount user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> ServiceException.unauthorized("Account no longer exists"));
        return issueTokens(user);
    }

    private AuthResponse issueTokens(UserAccount user) {
        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getId(), user.getEmail(), user.getRoleList()
        );
        byte[] randomBytes = new byte[48];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        refreshTokenRepository.save(new RefreshToken(
                UUID.randomUUID(),
                user.getId(),
                sha256(rawRefreshToken),
                Instant.now().plusSeconds(refreshTokenTtlSeconds)
        ));
        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                jwtTokenProvider.getAccessTokenTtlSeconds(),
                new UserProfile(user.getId(), user.getEmail(), user.getFullName(), user.getRoleList())
        );
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }
}

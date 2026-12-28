package com.platform.auth;

import com.platform.auth.service.AuthService;
import com.platform.auth.web.AuthDtos.AuthResponse;
import com.platform.auth.web.AuthDtos.LoginRequest;
import com.platform.auth.web.AuthDtos.RefreshRequest;
import com.platform.auth.web.AuthDtos.RegisterRequest;
import com.platform.common.web.ServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:authdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.jwt.secret=test-secret-key-with-at-least-32-characters-length"
})
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Test
    void registersLogsInAndRotatesRefreshTokenAtomically() {
        AuthResponse reg = authService.register(
                new RegisterRequest("buyer@eks.dev", "StrongPass123!", "Buyer One")
        );
        assertThat(reg.accessToken()).isNotBlank();
        assertThat(reg.user().roles()).containsExactly("ROLE_USER");

        AuthResponse login = authService.login(new LoginRequest("buyer@eks.dev", "StrongPass123!"));
        assertThat(login.user().email()).isEqualTo("buyer@eks.dev");

        AuthResponse refreshed = authService.refresh(new RefreshRequest(login.refreshToken()));
        assertThat(refreshed.refreshToken()).isNotEqualTo(login.refreshToken());

        // Replaying the already-rotated refresh token must fail
        assertThatThrownBy(() -> authService.refresh(new RefreshRequest(login.refreshToken())))
                .isInstanceOf(ServiceException.class);
    }
}

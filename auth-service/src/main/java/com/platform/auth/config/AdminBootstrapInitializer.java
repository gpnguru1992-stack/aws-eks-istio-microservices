package com.platform.auth.config;

import com.platform.auth.domain.UserAccount;
import com.platform.auth.repository.UserAccountRepository;
import com.platform.auth.web.AuthDtos.LoginRequest;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminFullName;

    public AdminBootstrapInitializer(
            UserAccountRepository userRepository,
            PasswordEncoder passwordEncoder,
            Validator validator,
            @Value("${app.bootstrap.admin.email:}") String adminEmail,
            @Value("${app.bootstrap.admin.password:}") String adminPassword,
            @Value("${app.bootstrap.admin.full-name:Platform Administrator}") String adminFullName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminFullName = adminFullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            return;
        }
        String normalizedEmail = adminEmail.trim().toLowerCase();
        if (!validator.validate(new LoginRequest(normalizedEmail, adminPassword)).isEmpty()) {
            throw new IllegalArgumentException("Bootstrap admin email is invalid: " + normalizedEmail);
        }
        if (adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Bootstrap admin password exceeds 72 UTF-8 bytes");
        }
        var existing = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent()) {
            if (!existing.get().getRoleList().contains("ROLE_ADMIN")) {
                throw new IllegalStateException("Bootstrap admin email belongs to a non-admin account");
            }
            return;
        }
        userRepository.save(new UserAccount(
                UUID.randomUUID(),
                normalizedEmail,
                passwordEncoder.encode(adminPassword),
                adminFullName,
                "ROLE_USER,ROLE_ADMIN"
        ));
        log.info("Bootstrapped initial administrator account {}", normalizedEmail);
    }
}

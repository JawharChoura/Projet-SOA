package com.billetterie.auth.config;

import com.billetterie.auth.model.AuthUser;
import com.billetterie.auth.model.UserRole;
import com.billetterie.auth.repository.AuthUserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private final AuthUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String lastName;
    private final String firstName;

    public AdminAccountInitializer(
            AuthUserRepository users,
            PasswordEncoder passwordEncoder,
            @Value("${auth.initial-admin.email:}") String email,
            @Value("${auth.initial-admin.password:}") String password,
            @Value("${auth.initial-admin.nom:Admin}") String lastName,
            @Value("${auth.initial-admin.prenom:Billetterie}") String firstName) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
        this.lastName = lastName;
        this.firstName = firstName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) {
            return;
        }
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (email.isBlank() || !email.contains("@") || passwordBytes < 12 || passwordBytes > 72
                || lastName.isBlank() || firstName.isBlank()) {
            throw new IllegalStateException(
                    "INITIAL_ADMIN_EMAIL et INITIAL_ADMIN_PASSWORD doivent être configurés; mot de passe: 12 à 72 octets");
        }

        var existing = users.findByEmail(email);
        if (existing.isPresent()) {
            if (!existing.get().getRoles().contains(UserRole.ADMIN)) {
                throw new IllegalStateException(
                        "Le compte INITIAL_ADMIN_EMAIL existe déjà sans le rôle ADMIN");
            }
            return;
        }

        AuthUser admin = new AuthUser(
                email,
                passwordEncoder.encode(password),
                lastName,
                firstName,
                null);
        admin.assignRole(UserRole.ADMIN, null);
        users.saveAndFlush(admin);
    }
}

package com.aquasol.user_service.config;

import com.aquasol.user_service.entity.Role;
import com.aquasol.user_service.entity.User;
import com.aquasol.user_service.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    /**
     * Cree le premier administrateur au premier demarrage (base vide).
     * Son mot de passe vient de ADMIN_PASSWORD (fichier .env du user-service), plus du code.
     * Un administrateur deja cree garde son mot de passe : la variable ne sert qu'a la creation.
     */
    @Bean
    CommandLineRunner createAdmin(UserRepository repo, PasswordEncoder encoder,
                                  @Value("${aquasol.admin.email:admin@aquasol.com}") String adminEmail,
                                  @Value("${aquasol.admin.password:}") String adminPassword) {
        return args -> {
            if (!repo.existsByEmail(adminEmail)) {
                if (adminPassword == null || adminPassword.length() < 8) {
                    throw new IllegalStateException(
                            "ADMIN_PASSWORD must be set (8 characters minimum) to create the first administrator.");
                }
                repo.save(User.builder()
                        .email(adminEmail)
                        .passwordHash(encoder.encode(adminPassword))
                        .firstName("Admin")
                        .lastName("AquaSol")
                        .role(Role.ADMIN)
                        .active(true)
                        .build());
            }
        };
    }
}

package com.aquasol.user_service.config;

import com.aquasol.user_service.entity.Role;
import com.aquasol.user_service.entity.User;
import com.aquasol.user_service.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner createAdmin(UserRepository repo, PasswordEncoder encoder) {
        return args -> {
            if (!repo.existsByEmail("admin@aquasol.com")) {
                repo.save(User.builder()
                        .email("admin@aquasol.com")
                        .passwordHash(encoder.encode("Admin123!"))
                        .firstName("Admin")
                        .lastName("AquaSol")
                        .role(Role.ADMIN)
                        .active(true)
                        .build());
            }
        };
    }
}

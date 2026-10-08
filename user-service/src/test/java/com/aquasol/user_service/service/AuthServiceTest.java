package com.aquasol.user_service.service;

import com.aquasol.user_service.dto.LoginRequest;
import com.aquasol.user_service.dto.LoginResponse;
import com.aquasol.user_service.entity.Role;
import com.aquasol.user_service.entity.User;
import com.aquasol.user_service.repository.UserRepository;
import com.aquasol.user_service.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private User activeUser() {
        return User.builder()
                .id(1L)
                .email("sana@aquasol.com")
                .passwordHash("hash")
                .firstName("Sana")
                .lastName("Asseknour")
                .role(Role.AGRICULTEUR)
                .active(true)
                .build();
    }

    @Test
    void login_avec_bons_identifiants_retourne_un_token() {
        User user = activeUser();
        when(userRepository.findByEmail("sana@aquasol.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Farmer123!", "hash")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("fake-token");

        LoginResponse response = authService.login(new LoginRequest("sana@aquasol.com", "Farmer123!"));

        assertEquals("fake-token", response.token());
        assertEquals("AGRICULTEUR", response.role());
    }

    @Test
    void login_avec_mauvais_mot_de_passe_est_refuse() {
        when(userRepository.findByEmail("sana@aquasol.com")).thenReturn(Optional.of(activeUser()));
        when(passwordEncoder.matches("mauvais", "hash")).thenReturn(false);

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("sana@aquasol.com", "mauvais")));
    }

    @Test
    void login_avec_compte_desactive_est_refuse() {
        User user = activeUser();
        user.setActive(false);
        when(userRepository.findByEmail("sana@aquasol.com")).thenReturn(Optional.of(user));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("sana@aquasol.com", "Farmer123!")));
    }

    @Test
    void login_avec_email_inconnu_est_refuse() {
        when(userRepository.findByEmail("inconnu@aquasol.com")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("inconnu@aquasol.com", "Farmer123!")));
    }
}
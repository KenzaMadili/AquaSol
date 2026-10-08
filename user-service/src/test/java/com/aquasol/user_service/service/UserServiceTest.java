package com.aquasol.user_service.service;

import com.aquasol.user_service.dto.CreateUserRequest;
import com.aquasol.user_service.dto.UserResponse;
import com.aquasol.user_service.entity.Role;
import com.aquasol.user_service.entity.User;
import com.aquasol.user_service.exception.EmailAlreadyUsedException;
import com.aquasol.user_service.exception.NotFoundException;
import com.aquasol.user_service.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private CreateUserRequest request() {
        return new CreateUserRequest("sana@aquasol.com", "Farmer123!", "Sana", "Asseknour", Role.AGRICULTEUR);
    }

    @Test
    void creation_avec_email_deja_utilise_est_refusee() {
        when(userRepository.existsByEmail("sana@aquasol.com")).thenReturn(true);

        assertThrows(EmailAlreadyUsedException.class, () -> userService.create(request()));
        verify(userRepository, never()).save(any());
    }

    @Test
    void creation_hache_le_mot_de_passe() {
        when(userRepository.existsByEmail("sana@aquasol.com")).thenReturn(false);
        when(passwordEncoder.encode("Farmer123!")).thenReturn("hash-bcrypt");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.create(request());

        assertEquals("sana@aquasol.com", response.email());
        assertEquals("AGRICULTEUR", response.role());
        verify(passwordEncoder).encode("Farmer123!");
    }

    @Test
    void desactivation_met_le_compte_inactif() {
        User user = User.builder().id(2L).email("sana@aquasol.com").passwordHash("hash")
                .firstName("Sana").lastName("Asseknour").role(Role.AGRICULTEUR).active(true).build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.setActive(2L, false);

        assertFalse(response.active());
    }

    @Test
    void utilisateur_inexistant_leve_une_erreur_404() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> userService.getById(99L));
    }
}
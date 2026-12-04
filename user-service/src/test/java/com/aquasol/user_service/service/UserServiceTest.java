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

    // ----- protection de l'administration -----

    private User admin(long id, String email) {
        return User.builder().id(id).email(email).passwordHash("hash")
                .firstName("Admin").lastName("AquaSol").role(Role.ADMIN).active(true).build();
    }

    @Test
    void un_admin_ne_peut_pas_desactiver_son_propre_compte() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin(1L, "admin@aquasol.com")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> userService.setActive(1L, false, "admin@aquasol.com"));

        assertEquals("You cannot disable your own account.", error.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void un_admin_ne_peut_pas_retirer_son_propre_role() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin(1L, "admin@aquasol.com")));

        assertThrows(IllegalArgumentException.class,
                () -> userService.setRole(1L, Role.AGRICULTEUR, "ADMIN@aquasol.com"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void le_dernier_admin_actif_ne_peut_pas_etre_desactive_ni_retrograde() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(admin(3L, "other@aquasol.com")));
        when(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).thenReturn(1L);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> userService.setActive(3L, false, "admin@aquasol.com"));
        assertEquals("At least one active administrator must remain.", error.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> userService.setRole(3L, Role.AGRICULTEUR, "admin@aquasol.com"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void un_autre_admin_peut_etre_desactive_s_il_en_reste_un() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(admin(3L, "other@aquasol.com")));
        when(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).thenReturn(2L);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertFalse(userService.setActive(3L, false, "admin@aquasol.com").active());
    }

    @Test
    void reactiver_un_compte_ou_promouvoir_un_agriculteur_reste_libre() {
        User farmer = User.builder().id(2L).email("sana@aquasol.com").passwordHash("hash")
                .firstName("Sana").lastName("Asseknour").role(Role.AGRICULTEUR).active(false).build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(farmer));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(true, userService.setActive(2L, true, "admin@aquasol.com").active());
        assertEquals("ADMIN", userService.setRole(2L, Role.ADMIN, "admin@aquasol.com").role());
    }
}

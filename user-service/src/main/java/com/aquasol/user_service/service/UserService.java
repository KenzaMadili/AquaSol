package com.aquasol.user_service.service;

import com.aquasol.user_service.dto.ChangePasswordRequest;
import com.aquasol.user_service.dto.CreateUserRequest;
import com.aquasol.user_service.dto.UpdateUserRequest;
import com.aquasol.user_service.dto.UserResponse;
import com.aquasol.user_service.entity.Role;
import com.aquasol.user_service.entity.User;
import com.aquasol.user_service.exception.EmailAlreadyUsedException;
import com.aquasol.user_service.exception.NotFoundException;
import com.aquasol.user_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // ----- profil (utilisateur connecté) -----

    public UserResponse getProfile(String email) {
        return UserResponse.from(findByEmail(email));
    }

    public UserResponse updateProfile(String email, UpdateUserRequest req) {
        User user = findByEmail(email);
        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        return UserResponse.from(userRepository.save(user));
    }

    public void changePassword(String email, ChangePasswordRequest req) {
        User user = findByEmail(email);
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Mot de passe actuel incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
    }

    // ----- administration -----

    public List<UserResponse> listAll() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    public UserResponse getById(Long id) {
        return UserResponse.from(findById(id));
    }

    public UserResponse create(CreateUserRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new EmailAlreadyUsedException("Cet email est déjà utilisé");
        }
        User user = User.builder()
                .email(req.email())
                .passwordHash(passwordEncoder.encode(req.password()))
                .firstName(req.firstName())
                .lastName(req.lastName())
                .role(req.role())
                .active(true)
                .build();
        return UserResponse.from(userRepository.save(user));
    }

    public UserResponse update(Long id, UpdateUserRequest req) {
        User user = findById(id);
        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        return UserResponse.from(userRepository.save(user));
    }

    public UserResponse setRole(Long id, Role role) {
        return setRole(id, role, null);
    }

    /** actorEmail : l'administrateur qui fait la demande (il ne peut pas retirer son propre role). */
    public UserResponse setRole(Long id, Role role, String actorEmail) {
        User user = findById(id);
        if (role != Role.ADMIN) {
            protectAdministration(user, actorEmail, "You cannot remove your own administrator role.");
        }
        user.setRole(role);
        return UserResponse.from(userRepository.save(user));
    }

    public UserResponse setActive(Long id, boolean active) {
        return setActive(id, active, null);
    }

    /** actorEmail : l'administrateur qui fait la demande (il ne peut pas desactiver son propre compte). */
    public UserResponse setActive(Long id, boolean active, String actorEmail) {
        User user = findById(id);
        if (!active) {
            protectAdministration(user, actorEmail, "You cannot disable your own account.");
        }
        user.setActive(active);
        return UserResponse.from(userRepository.save(user));
    }

    /**
     * Evite de se retrouver sans administrateur : on ne peut ni se retirer soi-meme,
     * ni retirer (desactiver ou retrograder) le dernier administrateur actif.
     */
    private void protectAdministration(User target, String actorEmail, String selfMessage) {
        if (actorEmail != null && actorEmail.equalsIgnoreCase(target.getEmail())) {
            throw new IllegalArgumentException(selfMessage);
        }
        if (target.getRole() == Role.ADMIN && target.isActive()
                && userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("At least one active administrator must remain.");
        }
    }

    private User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }

    private User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }
}

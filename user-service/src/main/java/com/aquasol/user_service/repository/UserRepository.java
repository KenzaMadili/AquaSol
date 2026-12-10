package com.aquasol.user_service.repository;

import com.aquasol.user_service.entity.Role;
import com.aquasol.user_service.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    /** Nombre de comptes actifs d'un role (pour ne jamais supprimer le dernier administrateur). */
    long countByRoleAndActiveTrue(Role role);
    boolean existsByEmail(String email);
}

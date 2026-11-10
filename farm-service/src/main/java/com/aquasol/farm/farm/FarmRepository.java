package com.aquasol.farm.farm;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FarmRepository extends JpaRepository<Farm, Long> {

    List<Farm> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    /** Toujours chercher avec le proprietaire : c'est ce qui isole les utilisateurs entre eux. */
    Optional<Farm> findByIdAndOwnerId(Long id, Long ownerId);
}

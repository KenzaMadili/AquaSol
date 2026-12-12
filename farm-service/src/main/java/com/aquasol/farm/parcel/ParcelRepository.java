package com.aquasol.farm.parcel;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParcelRepository extends JpaRepository<Parcel, Long> {

    List<Parcel> findByFarmIdOrderByIdAsc(Long farmId);

    /** Parcelle d'UNE exploitation appartenant a CE proprietaire : c'est ce qui isole les utilisateurs. */
    Optional<Parcel> findByIdAndFarmIdAndFarmOwnerId(Long id, Long farmId, Long ownerId);

    /** Somme des superficies des parcelles d'une exploitation (null s'il n'y en a aucune). */
    @Query("select sum(p.areaHectares) from Parcel p where p.farm.id = :farmId")
    BigDecimal sumAreaByFarmId(@Param("farmId") Long farmId);

    /** Idem, en excluant une parcelle (cas de la modification). */
    @Query("select sum(p.areaHectares) from Parcel p where p.farm.id = :farmId and p.id <> :excludeId")
    BigDecimal sumAreaByFarmIdExcluding(@Param("farmId") Long farmId, @Param("excludeId") Long excludeId);
}

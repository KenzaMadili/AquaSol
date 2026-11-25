package com.aquasol.irrigation.recommendation.repository;

import com.aquasol.irrigation.recommendation.entity.IrrigationRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface RecommendationRepository
        extends JpaRepository<IrrigationRecommendation, Long> {

    List<IrrigationRecommendation> findByUserIdOrderByGeneratedAtDesc(Long userId);

    List<IrrigationRecommendation> findByUserIdAndParcelIdOrderByGeneratedAtDesc(Long userId, Long parcelId);

    Optional<IrrigationRecommendation> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from IrrigationRecommendation r where r.id = :id and r.userId = :userId")
    Optional<IrrigationRecommendation> findByIdAndUserIdForUpdate(
            @Param("id") Long id,
            @Param("userId") Long userId);
}

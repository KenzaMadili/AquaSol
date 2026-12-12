package com.aquasol.farm.crop;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ParcelCropRepository extends JpaRepository<ParcelCrop, Long> {

    List<ParcelCrop> findByParcelIdOrderByPlantingDateDescIdDesc(Long parcelId);

    Optional<ParcelCrop> findByIdAndParcelId(Long id, Long parcelId);

    boolean existsByParcelIdAndStatus(Long parcelId, CropStatus status);

    boolean existsByParcelIdAndStatusAndIdNot(Long parcelId, CropStatus status, Long id);

    List<ParcelCrop> findByStatusAndExpectedHarvestDateLessThanEqual(CropStatus status, LocalDate date);
}

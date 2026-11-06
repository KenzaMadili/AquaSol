package com.aquasol.farm.crop;

import java.util.List;

import com.aquasol.farm.common.BusinessRuleException;
import com.aquasol.farm.parcel.Parcel;
import com.aquasol.farm.parcel.ParcelNotFoundException;
import com.aquasol.farm.parcel.ParcelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ParcelCropService {

    private static final String ALREADY_ACTIVE =
            "Cette parcelle a deja une culture active : recoltez-la (statut HARVESTED) avant d'en associer une autre";

    private final ParcelCropRepository crops;
    private final ParcelRepository parcels;

    public ParcelCropService(ParcelCropRepository crops, ParcelRepository parcels) {
        this.crops = crops;
        this.parcels = parcels;
    }

    public ParcelCropResponse create(Long ownerId, Long farmId, Long parcelId, ParcelCropRequest request) {
        Parcel parcel = findOwnedParcel(ownerId, farmId, parcelId);
        CropStatus status = request.status() == null ? CropStatus.ACTIVE : request.status();
        if (status == CropStatus.ACTIVE && crops.existsByParcelIdAndStatus(parcel.getId(), CropStatus.ACTIVE)) {
            throw new BusinessRuleException(ALREADY_ACTIVE);
        }
        ParcelCrop crop = new ParcelCrop(parcel, request.cropName().trim(), request.plantingDate(),
                request.expectedHarvestDate(), status);
        return ParcelCropResponse.from(crops.save(crop));
    }

    @Transactional(readOnly = true)
    public List<ParcelCropResponse> list(Long ownerId, Long farmId, Long parcelId) {
        Parcel parcel = findOwnedParcel(ownerId, farmId, parcelId);
        return crops.findByParcelIdOrderByPlantingDateDescIdDesc(parcel.getId()).stream()
                .map(ParcelCropResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ParcelCropResponse get(Long ownerId, Long farmId, Long parcelId, Long cropId) {
        return ParcelCropResponse.from(findCrop(ownerId, farmId, parcelId, cropId));
    }

    public ParcelCropResponse update(Long ownerId, Long farmId, Long parcelId, Long cropId,
                                     ParcelCropRequest request) {
        ParcelCrop crop = findCrop(ownerId, farmId, parcelId, cropId);
        CropStatus status = request.status() == null ? crop.getStatus() : request.status();
        if (status == CropStatus.ACTIVE
                && crops.existsByParcelIdAndStatusAndIdNot(crop.getParcel().getId(), CropStatus.ACTIVE,
                crop.getId())) {
            throw new BusinessRuleException(ALREADY_ACTIVE);
        }
        crop.update(request.cropName().trim(), request.plantingDate(), request.expectedHarvestDate(), status);
        return ParcelCropResponse.from(crops.save(crop));
    }

    public void delete(Long ownerId, Long farmId, Long parcelId, Long cropId) {
        crops.delete(findCrop(ownerId, farmId, parcelId, cropId));
    }

    private Parcel findOwnedParcel(Long ownerId, Long farmId, Long parcelId) {
        return parcels.findByIdAndFarmIdAndFarmOwnerId(parcelId, farmId, ownerId)
                .orElseThrow(() -> new ParcelNotFoundException(parcelId));
    }

    private ParcelCrop findCrop(Long ownerId, Long farmId, Long parcelId, Long cropId) {
        Parcel parcel = findOwnedParcel(ownerId, farmId, parcelId);
        return crops.findByIdAndParcelId(cropId, parcel.getId())
                .orElseThrow(() -> new ParcelCropNotFoundException(cropId));
    }
}

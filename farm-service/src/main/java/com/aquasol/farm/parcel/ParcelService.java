package com.aquasol.farm.parcel;

import java.math.BigDecimal;
import java.util.List;

import com.aquasol.farm.common.BusinessRuleException;
import com.aquasol.farm.farm.Farm;
import com.aquasol.farm.farm.FarmNotFoundException;
import com.aquasol.farm.farm.FarmRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ParcelService {

    private final ParcelRepository parcels;
    private final FarmRepository farms;

    public ParcelService(ParcelRepository parcels, FarmRepository farms) {
        this.parcels = parcels;
        this.farms = farms;
    }

    public ParcelResponse create(Long ownerId, Long farmId, ParcelRequest request) {
        Farm farm = findOwnedFarm(ownerId, farmId);
        checkAreaFits(farm, null, request.areaHectares());
        Parcel parcel = new Parcel(request.name().trim(), request.location().trim(), request.areaHectares(), farm);
        return ParcelResponse.from(parcels.save(parcel));
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> list(Long ownerId, Long farmId) {
        Farm farm = findOwnedFarm(ownerId, farmId);
        return parcels.findByFarmIdOrderByIdAsc(farm.getId()).stream().map(ParcelResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ParcelResponse get(Long ownerId, Long farmId, Long parcelId) {
        return ParcelResponse.from(findOwnedParcel(ownerId, farmId, parcelId));
    }

    public ParcelResponse update(Long ownerId, Long farmId, Long parcelId, ParcelRequest request) {
        Parcel parcel = findOwnedParcel(ownerId, farmId, parcelId);
        checkAreaFits(parcel.getFarm(), parcel.getId(), request.areaHectares());
        parcel.update(request.name().trim(), request.location().trim(), request.areaHectares());
        return ParcelResponse.from(parcels.save(parcel));
    }

    public void delete(Long ownerId, Long farmId, Long parcelId) {
        parcels.delete(findOwnedParcel(ownerId, farmId, parcelId));
    }

    private Farm findOwnedFarm(Long ownerId, Long farmId) {
        return farms.findByIdAndOwnerId(farmId, ownerId).orElseThrow(() -> new FarmNotFoundException(farmId));
    }

    private Parcel findOwnedParcel(Long ownerId, Long farmId, Long parcelId) {
        return parcels.findByIdAndFarmIdAndFarmOwnerId(parcelId, farmId, ownerId)
                .orElseThrow(() -> new ParcelNotFoundException(parcelId));
    }

    /** Regle metier : la somme des parcelles ne peut pas depasser la superficie de l'exploitation. */
    private void checkAreaFits(Farm farm, Long excludedParcelId, BigDecimal newArea) {
        BigDecimal used = excludedParcelId == null
                ? parcels.sumAreaByFarmId(farm.getId())
                : parcels.sumAreaByFarmIdExcluding(farm.getId(), excludedParcelId);
        if (used == null) {
            used = BigDecimal.ZERO;
        }
        BigDecimal total = used.add(newArea);
        if (total.compareTo(farm.getAreaHectares()) > 0) {
            throw new BusinessRuleException("La somme des superficies des parcelles (" + total.toPlainString()
                    + " ha) depasse la superficie de l'exploitation (" + farm.getAreaHectares().toPlainString()
                    + " ha)");
        }
    }
}

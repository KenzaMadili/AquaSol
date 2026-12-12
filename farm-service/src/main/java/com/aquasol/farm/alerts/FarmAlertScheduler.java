package com.aquasol.farm.alerts;

import com.aquasol.farm.crop.CropStatus;
import com.aquasol.farm.crop.ParcelCropRepository;
import com.aquasol.farm.farm.FarmRepository;
import com.aquasol.farm.parcel.ParcelRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;

/** Evaluates crop calendar and available farm area without changing farm records. */
@Component
public class FarmAlertScheduler {
    private final FarmRepository farms;
    private final ParcelRepository parcels;
    private final ParcelCropRepository crops;
    private final FarmAlertPublisher publisher;
    private final Clock clock = Clock.system(ZoneId.of("Africa/Casablanca"));
    private final int harvestApproachingDays;
    private final BigDecimal minimumAvailableArea;

    public FarmAlertScheduler(FarmRepository farms, ParcelRepository parcels, ParcelCropRepository crops,
            FarmAlertPublisher publisher,
            @Value("${alerts.farm.harvest-approaching-days:7}") int harvestApproachingDays,
            @Value("${alerts.farm.minimum-available-area-hectares:1}") BigDecimal minimumAvailableArea) {
        this.farms = farms; this.parcels = parcels; this.crops = crops; this.publisher = publisher;
        this.harvestApproachingDays = Math.max(0, harvestApproachingDays);
        this.minimumAvailableArea = minimumAvailableArea.max(BigDecimal.ZERO);
    }

    @Scheduled(fixedDelayString = "${alerts.farm.scan-interval-ms:1800000}", initialDelay = 10000)
    @Transactional(readOnly = true)
    public void evaluate() {
        LocalDate today = LocalDate.now(clock);
        LocalDate horizon = today.plusDays(harvestApproachingDays);
        for (var crop : crops.findByStatusAndExpectedHarvestDateLessThanEqual(CropStatus.ACTIVE, horizon)) {
            if (crop.getExpectedHarvestDate() == null) continue;
            Long farmId = crop.getParcel().getFarm().getId();
            boolean ready = !crop.getExpectedHarvestDate().isAfter(today);
            String type = ready ? "CROP_READY_FOR_HARVEST" : "HARVEST_APPROACHING";
            String text = ready ? crop.getCropName() + " is ready for harvest on parcel " + crop.getParcel().getName() + "."
                    : "Harvest is approaching for " + crop.getCropName() + " on parcel " + crop.getParcel().getName() + ".";
            publisher.publish(farmId, "farm:crop:" + crop.getId() + ":" + type, type,
                    ready ? "INFO" : "MEDIUM", text, Map.of("cropId", crop.getId().toString(),
                            "parcelId", crop.getParcel().getId().toString(),
                            "expectedHarvestDate", crop.getExpectedHarvestDate().toString()));
        }

        for (var parcel : parcels.findAll()) {
            if (!crops.existsByParcelIdAndStatus(parcel.getId(), CropStatus.ACTIVE)) {
                publisher.publish(parcel.getFarm().getId(), "farm:parcel:" + parcel.getId() + ":EMPTY_PARCEL:" + today,
                        "EMPTY_PARCEL", "INFO", "Parcel " + parcel.getName() + " has no active crop.",
                        Map.of("parcelId", parcel.getId().toString()));
            }
        }

        for (var farm : farms.findAll()) {
            BigDecimal used = parcels.sumAreaByFarmId(farm.getId());
            if (used == null) used = BigDecimal.ZERO;
            BigDecimal available = farm.getAreaHectares().subtract(used);
            if (available.compareTo(minimumAvailableArea) < 0) {
                publisher.publish(farm.getId(), "farm:" + farm.getId() + ":INSUFFICIENT_AVAILABLE_AREA:" + today,
                        "INSUFFICIENT_AVAILABLE_AREA", "MEDIUM",
                        "Available farm area is below " + minimumAvailableArea.stripTrailingZeros().toPlainString() + " ha.",
                        Map.of("availableAreaHectares", available.toPlainString(),
                                "minimumAreaHectares", minimumAvailableArea.toPlainString()));
            }
        }
    }
}

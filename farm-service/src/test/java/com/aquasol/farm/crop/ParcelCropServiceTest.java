package com.aquasol.farm.crop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import com.aquasol.farm.common.BusinessRuleException;
import com.aquasol.farm.parcel.Parcel;
import com.aquasol.farm.parcel.ParcelNotFoundException;
import com.aquasol.farm.parcel.ParcelRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ParcelCropServiceTest {

    private static final LocalDate PLANTING = LocalDate.of(2026, 3, 1);
    private static final LocalDate HARVEST = LocalDate.of(2026, 7, 1);

    @Mock
    private ParcelCropRepository crops;
    @Mock
    private ParcelRepository parcels;

    private ParcelCropService service;
    private Parcel parcel;

    @BeforeEach
    void setUp() {
        service = new ParcelCropService(crops, parcels);
        parcel = mock(Parcel.class);
        when(parcel.getId()).thenReturn(5L);
        when(parcels.findByIdAndFarmIdAndFarmOwnerId(5L, 1L, 7L)).thenReturn(Optional.of(parcel));
        when(crops.save(any(ParcelCrop.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createDefaultsToActive() {
        when(crops.existsByParcelIdAndStatus(5L, CropStatus.ACTIVE)).thenReturn(false);

        ParcelCropResponse response = service.create(7L, 1L, 5L,
                new ParcelCropRequest(" Tomate ", PLANTING, HARVEST, null));

        assertThat(response.status()).isEqualTo(CropStatus.ACTIVE);
        assertThat(response.cropName()).isEqualTo("Tomate");
    }

    @Test
    void createRejectedWhenParcelAlreadyHasActiveCrop() {
        when(crops.existsByParcelIdAndStatus(5L, CropStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> service.create(7L, 1L, 5L, new ParcelCropRequest("Ble", PLANTING, null, null)))
                .isInstanceOf(BusinessRuleException.class);
        verify(crops, never()).save(any());
    }

    @Test
    void harvestedCropCanBeAddedEvenIfAnActiveOneExists() {
        when(crops.existsByParcelIdAndStatus(5L, CropStatus.ACTIVE)).thenReturn(true);

        ParcelCropResponse response = service.create(7L, 1L, 5L,
                new ParcelCropRequest("Ble", PLANTING, HARVEST, CropStatus.HARVESTED));

        assertThat(response.status()).isEqualTo(CropStatus.HARVESTED);
    }

    @Test
    void createFailsWhenParcelNotOwned() {
        assertThatThrownBy(() -> service.create(99L, 1L, 5L, new ParcelCropRequest("Ble", PLANTING, null, null)))
                .isInstanceOf(ParcelNotFoundException.class);
    }

    @Test
    void updateKeepsStatusWhenNotProvided() {
        ParcelCrop crop = new ParcelCrop(parcel, "Ble", PLANTING, null, CropStatus.HARVESTED);
        when(crops.findByIdAndParcelId(9L, 5L)).thenReturn(Optional.of(crop));

        ParcelCropResponse response = service.update(7L, 1L, 5L, 9L,
                new ParcelCropRequest("Orge", PLANTING, HARVEST, null));

        assertThat(response.cropName()).isEqualTo("Orge");
        assertThat(response.status()).isEqualTo(CropStatus.HARVESTED);
    }

    @Test
    void reactivatingCropRejectedWhenAnotherIsActive() {
        ParcelCrop crop = new ParcelCrop(parcel, "Ble", PLANTING, null, CropStatus.HARVESTED);
        when(crops.findByIdAndParcelId(9L, 5L)).thenReturn(Optional.of(crop));
        when(crops.existsByParcelIdAndStatusAndIdNot(5L, CropStatus.ACTIVE, null)).thenReturn(true);

        assertThatThrownBy(() -> service.update(7L, 1L, 5L, 9L,
                new ParcelCropRequest("Ble", PLANTING, null, CropStatus.ACTIVE)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void getUnknownCropFails() {
        when(crops.findByIdAndParcelId(9L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(7L, 1L, 5L, 9L)).isInstanceOf(ParcelCropNotFoundException.class);
    }
}

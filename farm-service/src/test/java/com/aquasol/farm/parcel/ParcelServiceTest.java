package com.aquasol.farm.parcel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import com.aquasol.farm.common.BusinessRuleException;
import com.aquasol.farm.farm.Farm;
import com.aquasol.farm.farm.FarmNotFoundException;
import com.aquasol.farm.farm.FarmRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ParcelServiceTest {

    @Mock
    private ParcelRepository parcels;
    @Mock
    private FarmRepository farms;

    private ParcelService service;
    private Farm farm;

    @BeforeEach
    void setUp() {
        service = new ParcelService(parcels, farms);
        farm = mock(Farm.class);
        when(farm.getId()).thenReturn(1L);
        when(farm.getAreaHectares()).thenReturn(new BigDecimal("10.00"));
        when(farms.findByIdAndOwnerId(1L, 7L)).thenReturn(Optional.of(farm));
        when(parcels.save(any(Parcel.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createsParcelWhenAreaFits() {
        when(parcels.sumAreaByFarmId(1L)).thenReturn(new BigDecimal("4.00"));

        ParcelResponse response = service.create(7L, 1L,
                new ParcelRequest("  P1 ", " Nord ", new BigDecimal("6.00")));

        assertThat(response.name()).isEqualTo("P1");
        assertThat(response.location()).isEqualTo("Nord");
        verify(parcels).save(any(Parcel.class));
    }

    @Test
    void rejectsParcelWhenTotalAreaExceedsFarmArea() {
        when(parcels.sumAreaByFarmId(1L)).thenReturn(new BigDecimal("4.00"));

        assertThatThrownBy(() -> service.create(7L, 1L, new ParcelRequest("P", "L", new BigDecimal("6.01"))))
                .isInstanceOf(BusinessRuleException.class);
        verify(parcels, never()).save(any());
    }

    @Test
    void firstParcelCanUseWholeFarm() {
        when(parcels.sumAreaByFarmId(1L)).thenReturn(null);

        ParcelResponse response = service.create(7L, 1L, new ParcelRequest("P", "L", new BigDecimal("10.00")));

        assertThat(response.areaHectares()).isEqualByComparingTo("10.00");
    }

    @Test
    void createFailsWhenFarmBelongsToSomeoneElse() {
        assertThatThrownBy(() -> service.create(99L, 1L, new ParcelRequest("P", "L", BigDecimal.ONE)))
                .isInstanceOf(FarmNotFoundException.class);
    }

    @Test
    void updateIgnoresTheParcelItselfWhenCheckingArea() {
        Parcel existing = new Parcel("Old", "Loc", new BigDecimal("5.00"), farm);
        ReflectionTestUtils.setField(existing, "id", 3L);
        when(parcels.findByIdAndFarmIdAndFarmOwnerId(3L, 1L, 7L)).thenReturn(Optional.of(existing));
        when(parcels.sumAreaByFarmIdExcluding(1L, 3L)).thenReturn(new BigDecimal("5.00"));

        ParcelResponse response = service.update(7L, 1L, 3L,
                new ParcelRequest("New", "Loc2", new BigDecimal("5.00")));

        assertThat(response.name()).isEqualTo("New");
    }

    @Test
    void getFailsWhenParcelNotOwned() {
        when(parcels.findByIdAndFarmIdAndFarmOwnerId(3L, 1L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L, 1L, 3L)).isInstanceOf(ParcelNotFoundException.class);
    }

    @Test
    void deleteFailsWhenParcelNotOwned() {
        when(parcels.findByIdAndFarmIdAndFarmOwnerId(3L, 1L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L, 1L, 3L)).isInstanceOf(ParcelNotFoundException.class);
        verify(parcels, never()).delete(any());
    }
}

package com.aquasol.farm.farm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FarmServiceTest {

    @Mock
    private FarmRepository repository;

    @InjectMocks
    private FarmService service;

    private static FarmRequest request() {
        return new FarmRequest("  Ferme Nord ", "Marrakech", new BigDecimal("12.50"));
    }

    @Test
    void createAssignsOwnerFromParameterAndTrimsFields() {
        when(repository.save(any(Farm.class))).thenAnswer(i -> i.getArgument(0));

        FarmResponse response = service.create(7L, request());

        assertEquals(7L, response.ownerId());
        assertEquals("Ferme Nord", response.name());
        assertEquals(new BigDecimal("12.50"), response.areaHectares());
    }

    @Test
    void listOnlyAsksForTheCallersFarms() {
        Farm farm = new Farm("Ferme", "Marrakech", new BigDecimal("3"), 7L);
        when(repository.findByOwnerIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(farm));

        List<FarmResponse> result = service.list(7L);

        assertEquals(1, result.size());
        verify(repository).findByOwnerIdOrderByCreatedAtDesc(7L);
    }

    @Test
    void getFarmOfAnotherOwnerThrowsNotFound() {
        when(repository.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> service.get(2L, 10L));
    }

    @Test
    void updateChangesFieldsOfOwnedFarm() {
        Farm farm = new Farm("Ancien", "Ancienne ville", new BigDecimal("1"), 7L);
        when(repository.findByIdAndOwnerId(10L, 7L)).thenReturn(Optional.of(farm));
        when(repository.save(farm)).thenReturn(farm);

        FarmResponse response = service.update(7L, 10L, request());

        assertEquals("Ferme Nord", response.name());
        assertEquals("Marrakech", response.location());
        assertEquals(7L, response.ownerId());
    }

    @Test
    void updateOfAnotherOwnersFarmThrowsAndSavesNothing() {
        when(repository.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> service.update(2L, 10L, request()));
        verify(repository, never()).save(any());
    }

    @Test
    void deleteRemovesOwnedFarm() {
        Farm farm = new Farm("Ferme", "Marrakech", new BigDecimal("3"), 7L);
        when(repository.findByIdAndOwnerId(10L, 7L)).thenReturn(Optional.of(farm));

        service.delete(7L, 10L);

        verify(repository).delete(farm);
    }

    @Test
    void deleteOfAnotherOwnersFarmThrowsAndDeletesNothing() {
        when(repository.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> service.delete(2L, 10L));
        verify(repository, never()).delete(any(Farm.class));
    }
}

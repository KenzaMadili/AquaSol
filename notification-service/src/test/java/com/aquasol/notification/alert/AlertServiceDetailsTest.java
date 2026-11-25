package com.aquasol.notification.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.aquasol.notification.common.AlertAccessDeniedException;
import com.aquasol.notification.common.AlertNotFoundException;
import com.aquasol.notification.farm.FarmDirectory;
import com.aquasol.notification.farm.FarmServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

/** AQUA-41 : tests unitaires de AlertService.details (sans Spring, sans base). */
class AlertServiceDetailsTest {

    private static final String AUTH = "Bearer abc";

    private AlertRepository repository;
    private FarmDirectory farmDirectory;
    private AlertService service;

    @BeforeEach
    void setUp() {
        repository = mock(AlertRepository.class);
        farmDirectory = mock(FarmDirectory.class);
        service = new AlertService(repository, farmDirectory, new AlertContextMapper(JsonMapper.builder().build()));
    }

    private Alert alert(long id, long farmId, String metadata) {
        Alert a = new Alert("evt-" + id, farmId, "water-service", AlertType.WATER_LEVEL_CRITICAL,
                AlertSeverity.CRITICAL, "Niveau critique", Instant.parse("2026-11-20T10:00:00Z"), metadata);
        ReflectionTestUtils.setField(a, "id", id);
        return a;
    }

    @Test
    void returnsTheDetailsOfAnExistingAlertOfTheUser() {
        when(repository.findById(42L)).thenReturn(Optional.of(alert(42, 5, "{\"level\":\"12\"}")));
        when(farmDirectory.farmIdsOf(AUTH)).thenReturn(List.of(5L, 6L));

        AlertDetailsResponseDTO dto = service.details(AUTH, 42L);

        assertThat(dto.id()).isEqualTo(42L);
        assertThat(dto.farmId()).isEqualTo(5L);
        assertThat(dto.sourceService()).isEqualTo("water-service");
        assertThat(dto.alertType()).isEqualTo(AlertType.WATER_LEVEL_CRITICAL);
        assertThat(dto.severity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(dto.message()).isEqualTo("Niveau critique");
        assertThat(dto.occurredAt()).isEqualTo(Instant.parse("2026-11-20T10:00:00Z"));
        assertThat(dto.createdAt()).isNotNull();
        assertThat(dto.status()).isEqualTo(AlertStatus.NEW);
        assertThat(dto.contextSummary()).containsEntry("level", "12");
    }

    @Test
    void throwsNotFoundForAnUnknownAlertWithoutCallingTheFarmService() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.details(AUTH, 99L)).isInstanceOf(AlertNotFoundException.class);
        verify(farmDirectory, never()).farmIdsOf(anyString());
    }

    @Test
    void throwsAccessDeniedWhenTheAlertBelongsToAnotherFarm() {
        when(repository.findById(42L)).thenReturn(Optional.of(alert(42, 8, null)));
        when(farmDirectory.farmIdsOf(AUTH)).thenReturn(List.of(5L));

        assertThatThrownBy(() -> service.details(AUTH, 42L)).isInstanceOf(AlertAccessDeniedException.class);
    }

    @Test
    void throwsAccessDeniedWhenTheUserHasNoFarm() {
        when(repository.findById(42L)).thenReturn(Optional.of(alert(42, 5, null)));
        when(farmDirectory.farmIdsOf(AUTH)).thenReturn(List.of());

        assertThatThrownBy(() -> service.details(AUTH, 42L)).isInstanceOf(AlertAccessDeniedException.class);
    }

    @Test
    void returnsAnEmptyContextWhenThereIsNone() {
        when(repository.findById(42L)).thenReturn(Optional.of(alert(42, 5, null)));
        when(farmDirectory.farmIdsOf(AUTH)).thenReturn(List.of(5L));

        assertThat(service.details(AUTH, 42L).contextSummary()).isEmpty();
    }

    @Test
    void neverExposesSensitiveContext() {
        when(repository.findById(42L)).thenReturn(
                Optional.of(alert(42, 5, "{\"level\":\"12\",\"dbPassword\":\"x\"}")));
        when(farmDirectory.farmIdsOf(AUTH)).thenReturn(List.of(5L));

        assertThat(service.details(AUTH, 42L).contextSummary()).containsOnlyKeys("level");
    }

    @Test
    void propagatesFarmServiceFailures() {
        when(repository.findById(42L)).thenReturn(Optional.of(alert(42, 5, null)));
        when(farmDirectory.farmIdsOf(AUTH)).thenThrow(new FarmServiceException("down", 503));

        assertThatThrownBy(() -> service.details(AUTH, 42L)).isInstanceOf(FarmServiceException.class);
    }
}

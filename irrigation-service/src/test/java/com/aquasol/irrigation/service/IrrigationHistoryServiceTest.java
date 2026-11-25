package com.aquasol.irrigation.service;

import com.aquasol.irrigation.dto.IrrigationHistoryItemDTO;
import com.aquasol.irrigation.dto.IrrigationHistoryResponseDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IrrigationHistoryServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private IrrigationHistoryService service;

    @BeforeEach
    void setUp() {
        service = new IrrigationHistoryService(jdbcTemplate);
    }

    @Test
    void shouldRejectNegativePage() {
        assertThatThrownBy(() ->
                service.getHistory(10L, null, null, null,
                        null, null, null, -1, 20)
        ).isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void shouldRejectInvalidPageSize() {
        assertThatThrownBy(() ->
                service.getHistory(10L, null, null, null,
                        null, null, null, 0, 101)
        ).isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void shouldRejectInvalidDatePeriod() {
        assertThatThrownBy(() ->
                service.getHistory(10L, null, null, null,
                        LocalDateTime.parse("2026-11-20T12:00:00"),
                        LocalDateTime.parse("2026-11-19T12:00:00"),
                        null, 0, 20)
        ).isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void shouldRejectUnknownStatus() {
        assertThatThrownBy(() ->
                service.getHistory(10L, null, null, null,
                        null, null, "UNKNOWN", 0, 20)
        ).isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void shouldRejectInvalidParcelId() {
        assertThatThrownBy(() ->
                service.getHistory(10L, null, 0L, null,
                        null, null, null, 0, 20)
        ).isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void shouldReturnEmptyHistory() {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Long.class), any(Object[].class)
        )).thenReturn(0L);

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<IrrigationHistoryItemDTO>>any(),
                any(Object[].class)
        )).thenReturn(List.of());

        IrrigationHistoryResponseDTO result =
                service.getHistory(10L, null, 999L, null,
                        null, null, null, 0, 20);

        assertThat(result.operations()).isEmpty();
        assertThat(result.totalElements()).isZero();
        assertThat(result.totalPages()).isZero();
    }

    @Test
    void shouldApplyFiltersAndPagination() {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Long.class), any(Object[].class)
        )).thenReturn(6L);

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<IrrigationHistoryItemDTO>>any(),
                any(Object[].class)
        )).thenReturn(List.of());

        service.getHistory(
                10L, 1L, 2L, 3L,
                LocalDateTime.parse("2026-11-19T00:00:00"),
                LocalDateTime.parse("2026-11-20T23:59:59"),
                "stopped", 1, 2
        );

        ArgumentCaptor<String> sqlCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(jdbcTemplate).query(
                sqlCaptor.capture(),
                ArgumentMatchers.<RowMapper<IrrigationHistoryItemDTO>>any(),
                any(Object[].class)
        );

        assertThat(sqlCaptor.getValue())
                .contains("farm_id = ?")
                .contains("parcel_id = ?")
                .contains("pump_id = ?")
                .contains("status = ?")
                .contains("occurred_at >= ?")
                .contains("occurred_at <= ?")
                .contains("ORDER BY occurred_at DESC")
                .contains("LIMIT ? OFFSET ?");
    }

    @Test
    void shouldCalculateActualDuration() throws Exception {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Long.class), any(Object[].class)
        )).thenReturn(1L);

        LocalDateTime start =
                LocalDateTime.parse("2026-11-19T10:00:00");
        LocalDateTime end =
                LocalDateTime.parse("2026-11-19T10:15:00");

        ResultSet rs = mock(ResultSet.class);

        when(rs.getTimestamp("scheduled_at")).thenReturn(null);
        when(rs.getTimestamp("started_at"))
                .thenReturn(Timestamp.valueOf(start));
        when(rs.getTimestamp("stopped_at"))
                .thenReturn(Timestamp.valueOf(end));

        when(rs.getLong("irrigation_id")).thenReturn(5L);
        when(rs.getLong("schedule_id")).thenReturn(0L);
        when(rs.getLong("pump_id")).thenReturn(3L);
        when(rs.getLong("parcel_id")).thenReturn(2L);
        when(rs.getInt("planned_duration_minutes")).thenReturn(0);

        when(rs.wasNull()).thenReturn(false, true, false, true);

        when(rs.getString("operation_type")).thenReturn("EXECUTED");
        when(rs.getString("status")).thenReturn("STOPPED");

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<IrrigationHistoryItemDTO>>any(),
                any(Object[].class)
        )).thenAnswer(invocation -> {
            RowMapper<IrrigationHistoryItemDTO> mapper =
                    invocation.getArgument(1);
            return List.of(mapper.mapRow(rs, 0));
        });

        IrrigationHistoryResponseDTO result =
                service.getHistory(10L, null, null, null,
                        null, null, null, 0, 20);

        IrrigationHistoryItemDTO item = result.operations().get(0);

        assertThat(item.irrigationId()).isEqualTo(5L);
        assertThat(item.durationMinutes()).isEqualTo(15);
        assertThat(item.status()).isEqualTo("STOPPED");
        assertThat(item.operationType()).isEqualTo("EXECUTED");
        assertThat(item.waterVolume()).isNull();
    }

    @Test
    void shouldAcceptAllDefinedStatuses() {
        for (String status : List.of(
                "RUNNING", "STOPPED", "SCHEDULED",
                "COMPLETED", "CANCELLED", "FAILED"
        )) {
            when(jdbcTemplate.queryForObject(
                    anyString(), eq(Long.class), any(Object[].class)
            )).thenReturn(0L);

            when(jdbcTemplate.query(
                    anyString(),
                    ArgumentMatchers.<RowMapper<IrrigationHistoryItemDTO>>any(),
                    any(Object[].class)
            )).thenReturn(List.of());

            IrrigationHistoryResponseDTO result =
                    service.getHistory(10L, null, null, null,
                            null, null, status, 0, 20);

            assertThat(result.totalElements()).isZero();
        }
    }
}

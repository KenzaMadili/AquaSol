
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.dto.IrrigationHistoryItemDTO;
import com.aquasol.irrigation.dto.IrrigationHistoryResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class IrrigationHistoryService {

    private static final Set<String> VALID_STATUSES = Set.of(
            "RUNNING",
            "STOPPED",
            "SCHEDULED",
            "COMPLETED",
            "CANCELLED",
            "FAILED"
    );

    private static final String HISTORY_QUERY = """
            SELECT * FROM (
                SELECT i.id AS irrigation_id,
                       CAST(NULL AS BIGINT) AS schedule_id,
                       i.farm_id,
                       i.parcel_id,
                       p.id AS pump_id,
                       'EXECUTED' AS operation_type,
                       CAST(i.status AS varchar) AS status,
                       CAST(NULL AS TIMESTAMP) AS scheduled_at,
                       i.started_at AS started_at,
                       i.stopped_at AS stopped_at,
                       CAST(NULL AS INTEGER) AS planned_duration_minutes,
                       i.started_at AS occurred_at,
                       i.id AS sort_id
                FROM irrigations i
                LEFT JOIN pumps p ON p.parcel_id = i.parcel_id
                WHERE i.user_id = ?

                UNION ALL

                SELECT CAST(NULL AS BIGINT) AS irrigation_id,
                       s.id AS schedule_id,
                       s.farm_id,
                       s.parcel_id,
                       p.id AS pump_id,
                       'SCHEDULED' AS operation_type,
                       CAST(s.status AS varchar) AS status,
                       CAST(s.scheduled_at AS timestamp) AS scheduled_at,
                       CAST(NULL AS TIMESTAMP) AS started_at,
                       CAST(NULL AS TIMESTAMP) AS stopped_at,
                       s.duration_minutes AS planned_duration_minutes,
                       CAST(s.scheduled_at AS timestamp) AS occurred_at,
                       s.id AS sort_id
                FROM irrigation_schedules s
                LEFT JOIN pumps p ON p.parcel_id = s.parcel_id
                WHERE s.user_id = ? AND s.irrigation_id IS NULL
            ) history
            WHERE 1 = 1
            """;

    private final JdbcTemplate jdbcTemplate;

    public IrrigationHistoryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public IrrigationHistoryResponseDTO getHistory(
            Long userId,
            Long farmId,
            Long parcelId,
            Long pumpId,
            LocalDateTime from,
            LocalDateTime to,
            String status,
            int page,
            int size
    ) {
        validateParameters(userId, farmId, parcelId, pumpId,
                from, to, status, page, size);

        String normalizedStatus = status == null
                ? null
                : status.trim().toUpperCase(Locale.ROOT);

        StringBuilder filters = new StringBuilder();
        List<Object> parameters = new ArrayList<>();

        parameters.add(userId);
        parameters.add(userId);

        appendFilter(filters, parameters, "farm_id", farmId);
        appendFilter(filters, parameters, "parcel_id", parcelId);
        appendFilter(filters, parameters, "pump_id", pumpId);
        appendFilter(filters, parameters, "status", normalizedStatus);
        appendDateFilter(filters, parameters, "occurred_at", from, ">=");
        appendDateFilter(filters, parameters, "occurred_at", to, "<=");

        String where = filters.toString();

        String countSql =
                "SELECT COUNT(*) FROM (" + HISTORY_QUERY
                        + ") history WHERE 1=1 " + where;

        Long total = jdbcTemplate.queryForObject(
                countSql,
                Long.class,
                parameters.toArray()
        );

        List<Object> pageParameters = new ArrayList<>(parameters);
        pageParameters.add(size);
        pageParameters.add((long) page * size);

        String dataSql =
                "SELECT * FROM (" + HISTORY_QUERY
                        + ") history WHERE 1=1 "
                        + where
                        + " ORDER BY occurred_at DESC, sort_id DESC, operation_type ASC"
                        + " LIMIT ? OFFSET ?";

        List<IrrigationHistoryItemDTO> operations =
                jdbcTemplate.query(
                        dataSql,
                        ROW_MAPPER,
                        pageParameters.toArray()
                );

        long totalElements = total == null ? 0 : total;
        int totalPages = (int) Math.ceil((double) totalElements / size);

        return new IrrigationHistoryResponseDTO(
                farmId,
                parcelId,
                operations,
                totalElements,
                page,
                size,
                totalPages
        );
    }

    private void validateParameters(
            Long userId,
            Long farmId,
            Long parcelId,
            Long pumpId,
            LocalDateTime from,
            LocalDateTime to,
            String status,
            int page,
            int size
    ) {
        if (userId == null || userId <= 0) {
            throw badRequest("Invalid user ID.");
        }

        if (farmId != null && farmId <= 0) {
            throw badRequest("Farm ID must be positive.");
        }

        if (parcelId != null && parcelId <= 0) {
            throw badRequest("Parcel ID must be positive.");
        }

        if (pumpId != null && pumpId <= 0) {
            throw badRequest("Pump ID must be positive.");
        }

        if (page < 0) {
            throw badRequest("Page must be greater than or equal to 0.");
        }

        if (size < 1 || size > 100) {
            throw badRequest("Size must be between 1 and 100.");
        }

        if (from != null && to != null && from.isAfter(to)) {
            throw badRequest("'from' must be before or equal to 'to'.");
        }

        if (status != null) {
            String normalized = status.trim().toUpperCase(Locale.ROOT);

            if (!VALID_STATUSES.contains(normalized)) {
                throw badRequest("Invalid irrigation status: " + status);
            }
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static void appendFilter(
            StringBuilder filters,
            List<Object> parameters,
            String column,
            Object value
    ) {
        if (value != null) {
            filters.append(" AND ").append(column).append(" = ?");
            parameters.add(value);
        }
    }

    private static void appendDateFilter(
            StringBuilder filters,
            List<Object> parameters,
            String column,
            LocalDateTime value,
            String operator
    ) {
        if (value != null) {
            filters.append(" AND ")
                    .append(column)
                    .append(' ')
                    .append(operator)
                    .append(" ?");
            parameters.add(Timestamp.valueOf(value));
        }
    }

    private static final RowMapper<IrrigationHistoryItemDTO> ROW_MAPPER =
            (rs, rowNum) -> {

                Timestamp scheduled = rs.getTimestamp("scheduled_at");
                Timestamp started = rs.getTimestamp("started_at");
                Timestamp stopped = rs.getTimestamp("stopped_at");

                LocalDateTime startedAt =
                        started == null ? null : started.toLocalDateTime();

                LocalDateTime stoppedAt =
                        stopped == null ? null : stopped.toLocalDateTime();

                Integer duration = startedAt != null && stoppedAt != null
                        ? Math.toIntExact(
                        Duration.between(startedAt, stoppedAt).toMinutes()
                )
                        : null;

                long irrigationIdValue = rs.getLong("irrigation_id");
                Long irrigationId = rs.wasNull() ? null : irrigationIdValue;

                long scheduleIdValue = rs.getLong("schedule_id");
                Long scheduleId = rs.wasNull() ? null : scheduleIdValue;

                long pumpIdValue = rs.getLong("pump_id");
                Long pumpId = rs.wasNull() ? null : pumpIdValue;

                int plannedValue = rs.getInt("planned_duration_minutes");
                Integer plannedDuration = rs.wasNull() ? null : plannedValue;

                return new IrrigationHistoryItemDTO(
                        irrigationId,
                        scheduleId,
                        rs.getLong("parcel_id"),
                        pumpId,
                        rs.getString("operation_type"),
                        rs.getString("status"),
                        scheduled == null ? null : scheduled.toLocalDateTime(),
                        startedAt,
                        stoppedAt,
                        duration,
                        plannedDuration,
                        null
                );
            };
}
package com.aquasol.notification.alert;

import java.util.List;

/** Une page d alertes, de la plus recente a la plus ancienne. */
public record AlertPageResponse(
        List<AlertResponseDTO> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}

package com.aquasol.dashboard.api;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Une section du tableau de bord : un statut, la raison si la donnee est partielle/absente, la date de la donnee
 * (asOf) et la donnee elle-meme. Les champs vides ne sont pas envoyes.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Section<T>(DataStatus status, String reason, Instant asOf, T data) {

    public static <T> Section<T> available(T data, Instant asOf) {
        return new Section<>(DataStatus.AVAILABLE, null, asOf, data);
    }

    public static <T> Section<T> stale(T data, Instant asOf, String reason) {
        return new Section<>(DataStatus.STALE, reason, asOf, data);
    }

    public static <T> Section<T> partial(T data, Instant asOf, String reason) {
        return new Section<>(DataStatus.PARTIAL, reason, asOf, data);
    }

    public static <T> Section<T> noData(String reason) {
        return new Section<>(DataStatus.NO_DATA, reason, null, null);
    }

    public static <T> Section<T> unavailable(String reason) {
        return new Section<>(DataStatus.UNAVAILABLE, reason, null, null);
    }
}

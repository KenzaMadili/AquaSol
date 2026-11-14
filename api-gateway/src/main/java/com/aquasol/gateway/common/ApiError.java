package com.aquasol.gateway.common;

import java.time.Instant;
import java.util.Map;

/** Format d'erreur produit par la Gateway (meme forme que les services, plus l'identifiant de requete). */
public record ApiError(Instant timestamp, int status, String error, String message,
                       Map<String, String> details, String requestId) {

    public static ApiError of(int status, String error, String message, String requestId) {
        return new ApiError(Instant.now(), status, error, message, Map.of(), requestId);
    }
}

package com.aquasol.gateway.common;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeoutException;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Erreurs produites par la Gateway elle-meme (route inconnue, service injoignable ou trop lent).
 * Les erreurs renvoyees par un service (400, 404, 409...) passent telles quelles : la Gateway ne les modifie pas.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Aucune route ne correspond. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> unknownRoute(NoResourceFoundException e, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "Aucune route ne correspond a cette adresse", request);
    }

    /** Service cible injoignable (503) ou qui ne repond pas a temps (504). */
    @ExceptionHandler({ResourceAccessException.class, IOException.class})
    public ResponseEntity<ApiError> backendProblem(Exception e, HttpServletRequest request) {
        log.warn("Service cible indisponible : {}", e.toString());
        if (isTimeout(e)) {
            return build(HttpStatus.GATEWAY_TIMEOUT, "Le service demande n'a pas repondu a temps", request);
        }
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Le service demande est indisponible", request);
    }

    static boolean isTimeout(Throwable t) {
        for (int i = 0; t != null && i < 10; i++, t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof HttpTimeoutException
                    || t instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), status.getReasonPhrase(), message, RequestIdFilter.idOf(request)));
    }
}

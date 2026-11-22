package com.aquasol.dashboard.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NoFarmException.class)
    public ResponseEntity<ApiError> noFarm(NoFarmException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(404, "Not Found", e.getMessage()));
    }

    @ExceptionHandler(FarmAccessDeniedException.class)
    public ResponseEntity<ApiError> forbidden(FarmAccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of(403, "Forbidden", e.getMessage()));
    }

    @ExceptionHandler(FarmServiceUnavailableException.class)
    public ResponseEntity<ApiError> farmServiceDown(FarmServiceUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.of(503, "Service Unavailable",
                        "Impossible d identifier votre exploitation pour le moment"));
    }

    /** Parametre mal forme (ex. farmId=abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> badParameter(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest()
                .body(ApiError.of(400, "Bad Request", "Parametre invalide : " + e.getName()));
    }
}

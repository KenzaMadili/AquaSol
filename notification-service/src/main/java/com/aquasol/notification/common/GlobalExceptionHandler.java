package com.aquasol.notification.common;

import com.aquasol.notification.farm.FarmServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApiError> invalid(InvalidRequestException e) {
        return ResponseEntity.badRequest().body(ApiError.of(400, "Bad Request", e.getMessage()));
    }

    /** Parametre mal forme (ex. severity=GRAVE, page=abc, alertId=abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> badParameter(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest()
                .body(ApiError.of(400, "Bad Request", "Parametre invalide : " + e.getName()));
    }

    /** AQUA-41 : l alerte n existe pas. */
    @ExceptionHandler(AlertNotFoundException.class)
    public ResponseEntity<ApiError> notFound(AlertNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of(404, "Not Found", e.getMessage()));
    }

    /** AQUA-41 : l alerte existe mais n est pas a l utilisateur. */
    @ExceptionHandler(AlertAccessDeniedException.class)
    public ResponseEntity<ApiError> forbidden(AlertAccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiError.of(403, "Forbidden", e.getMessage()));
    }

    /** Le Farm Service (qui dit quelles exploitations appartiennent a l utilisateur) ne repond pas. */
    @ExceptionHandler(FarmServiceException.class)
    public ResponseEntity<ApiError> farmServiceUnavailable(FarmServiceException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.of(503, "Service Unavailable", "Impossible de verifier vos exploitations pour le moment"));
    }
}

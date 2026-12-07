package com.aquasol.solar.api;

import com.aquasol.solar.installation.SolarInstallationNotFoundException;
import com.aquasol.solar.installation.SolarInstallationConflictException;
import com.aquasol.solar.installation.SolarFarmNotAccessibleException;

import com.aquasol.solar.ingest.InvalidSolarEventException;
import com.aquasol.solar.farm.FarmServiceException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class SolarExceptionHandler {

    public record ErrorResponse(
            Instant timestamp,
            int status,
            String error,
            String message
    ) { }

    // Installation not found
    @ExceptionHandler(SolarInstallationNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(
            SolarInstallationNotFoundException exception) {

        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    // Invalid data
    @ExceptionHandler({
            IllegalArgumentException.class,
            InvalidSolarEventException.class
    })
    public ResponseEntity<ErrorResponse> invalid(
            IllegalArgumentException exception) {

        return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    // Invalid request body validation
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(
            MethodArgumentNotValidException exception) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(fieldError -> fieldError.getDefaultMessage())
                .findFirst()
                .orElse("Invalid request data");

        return error(HttpStatus.BAD_REQUEST, message);
    }

    // Duplicate installation
    @ExceptionHandler(SolarInstallationConflictException.class)
    public ResponseEntity<ErrorResponse> conflict(
            SolarInstallationConflictException exception) {

        return error(HttpStatus.CONFLICT, exception.getMessage());
    }

    // Farm not accessible
    @ExceptionHandler(SolarFarmNotAccessibleException.class)
    public ResponseEntity<ErrorResponse> farmNotAccessible(
            SolarFarmNotAccessibleException exception) {

        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    // Farm Service errors
    @ExceptionHandler(FarmServiceException.class)
    public ResponseEntity<ErrorResponse> farmServiceFailure(
            FarmServiceException exception) {

        HttpStatus status = HttpStatus.resolve(exception.getStatus());

        if (status == null || status.is5xxServerError()) {
            status = HttpStatus.SERVICE_UNAVAILABLE;
        }

        return error(status, exception.getMessage());
    }

    private ResponseEntity<ErrorResponse> error(
            HttpStatus status,
            String message) {

        return ResponseEntity.status(status).body(
                new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        message
                )
        );
    }
}
package com.aquasol.solar.api;

import com.aquasol.solar.installation.SolarInstallationNotFoundException;
import com.aquasol.solar.ingest.InvalidSolarEventException;
import com.aquasol.solar.farm.FarmServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class SolarExceptionHandler {
    public record ErrorResponse(Instant timestamp, int status, String error, String message) { }

    @ExceptionHandler(SolarInstallationNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(SolarInstallationNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, InvalidSolarEventException.class})
    public ResponseEntity<ErrorResponse> invalid(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(FarmServiceException.class)
    public ResponseEntity<ErrorResponse> farmServiceFailure(FarmServiceException exception) {
        HttpStatus status = HttpStatus.resolve(exception.getStatus());
        if (status == null || status.is5xxServerError()) status = HttpStatus.SERVICE_UNAVAILABLE;
        return error(status, exception.getMessage());
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(Instant.now(), status.value(),
                status.getReasonPhrase(), message));
    }
}

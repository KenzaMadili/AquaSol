package com.aquasol.weather.api;

import com.aquasol.weather.exception.WeatherProviderException;
import com.aquasol.weather.exception.WeatherRateLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class WeatherExceptionHandler {
    public record ErrorResponse(Instant timestamp, int status, String error, String message) { }

    @ExceptionHandler(WeatherProviderException.class)
    public ResponseEntity<ErrorResponse> providerUnavailable(WeatherProviderException exception) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Weather provider unavailable");
    }

    @ExceptionHandler(WeatherRateLimitException.class)
    public ResponseEntity<ErrorResponse> rateLimited(WeatherRateLimitException exception) {
        return error(HttpStatus.TOO_MANY_REQUESTS, "Weather request limit reached");
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), message));
    }
}

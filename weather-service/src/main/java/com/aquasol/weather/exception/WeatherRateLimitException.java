package com.aquasol.weather.exception;

public class WeatherRateLimitException extends RuntimeException {
    public WeatherRateLimitException(String message) { super(message); }
}

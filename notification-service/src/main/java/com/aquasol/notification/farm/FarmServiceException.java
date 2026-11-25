package com.aquasol.notification.farm;

public class FarmServiceException extends RuntimeException {

    private final int statusCode;

    public FarmServiceException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}

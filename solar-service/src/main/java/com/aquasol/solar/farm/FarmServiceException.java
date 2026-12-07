package com.aquasol.solar.farm;

public class FarmServiceException extends RuntimeException {
    private final int status;

    public FarmServiceException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int getStatus() { return status; }
}

package com.aquasol.solar.installation;

public class SolarInstallationConflictException extends RuntimeException {
    public SolarInstallationConflictException(String installationId) {
        super("Solar installation already exists: " + installationId);
    }
}
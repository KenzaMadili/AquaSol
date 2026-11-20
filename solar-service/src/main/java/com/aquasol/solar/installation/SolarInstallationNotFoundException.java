package com.aquasol.solar.installation;

public class SolarInstallationNotFoundException extends RuntimeException {
    public SolarInstallationNotFoundException(String installationId) {
        super("Solar installation not found: " + installationId);
    }
}

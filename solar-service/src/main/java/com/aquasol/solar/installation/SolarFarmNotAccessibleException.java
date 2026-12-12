package com.aquasol.solar.installation;

public class SolarFarmNotAccessibleException extends RuntimeException {
    public SolarFarmNotAccessibleException(Long farmId) {
        super("Farm not found or not accessible: " + farmId);
    }
}
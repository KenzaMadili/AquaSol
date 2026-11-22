package com.aquasol.dashboard.client;

/**
 * Un appel a un autre service a echoue. status = code HTTP recu, ou 0 si le service n a pas repondu
 * (injoignable, trop lent, reponse illisible).
 */
public class ServiceCallException extends RuntimeException {

    private final int status;

    public ServiceCallException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}

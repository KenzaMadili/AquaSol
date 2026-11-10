package com.aquasol.farm.common;

/** Regle metier violee (donnees valides mais operation impossible) -> reponse 409. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}

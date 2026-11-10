package com.aquasol.farm.farm;

/** Exploitation inexistante OU appartenant a quelqu'un d'autre (meme reponse volontairement). */
public class FarmNotFoundException extends RuntimeException {

    public FarmNotFoundException(Long id) {
        super("Exploitation introuvable : " + id);
    }
}

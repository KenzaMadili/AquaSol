package com.aquasol.farm.parcel;

/** Parcelle inexistante, d'une autre exploitation OU d'un autre proprietaire (meme reponse volontairement). */
public class ParcelNotFoundException extends RuntimeException {

    public ParcelNotFoundException(Long id) {
        super("Parcelle introuvable : " + id);
    }
}

package com.aquasol.farm.crop;

public class ParcelCropNotFoundException extends RuntimeException {

    public ParcelCropNotFoundException(Long id) {
        super("Culture de parcelle introuvable : " + id);
    }
}

package com.aquasol.farm.farm;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Corps des requetes de creation et de modification. Le proprietaire n'en fait PAS partie. */
public record FarmRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas depasser 100 caracteres")
        String name,

        @NotBlank(message = "La localisation est obligatoire")
        @Size(max = 255, message = "La localisation ne doit pas depasser 255 caracteres")
        String location,

        @NotNull(message = "La superficie est obligatoire")
        @Positive(message = "La superficie doit etre strictement positive")
        @Digits(integer = 10, fraction = 2, message = "Superficie invalide (10 chiffres max, 2 decimales)")
        BigDecimal areaHectares) {
}

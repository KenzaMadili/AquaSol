package com.aquasol.farm.crop;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de l'association culture-parcelle.
 * status est facultatif : ACTIVE par defaut a la creation, inchange a la modification.
 */
public record ParcelCropRequest(
        @NotBlank(message = "Le nom de la culture est obligatoire")
        @Size(max = 100, message = "Le nom de la culture ne doit pas depasser 100 caracteres")
        String cropName,

        @NotNull(message = "La date de plantation est obligatoire")
        LocalDate plantingDate,

        LocalDate expectedHarvestDate,

        CropStatus status) {

    @JsonIgnore
    @AssertTrue(message = "La date de recolte prevue doit etre posterieure a la date de plantation")
    public boolean isHarvestDateAfterPlantingDate() {
        return plantingDate == null || expectedHarvestDate == null || expectedHarvestDate.isAfter(plantingDate);
    }
}

package com.aquasol.irrigation.recommendation.engine;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Besoins en eau par culture : chaque culture a son propre seuil d'humidite et son propre besoin en eau.
 *
 * - thresholdPercent : en dessous, la parcelle est trop seche pour cette culture ;
 * - waterNeedFactor : multiplie le dosage de base (mm d'eau par point d'humidite manquant).
 *   1.2 = culture gourmande (tomate), 0.6 = culture sobre (olivier).
 *
 * Valeurs indicatives, a valider par l'equipe. Une culture inconnue garde les reglages generaux.
 * Les noms sont compares sans majuscules ni accents, en francais ou en anglais ("Blé tendre" -> Blé).
 */
public final class CropProfiles {

    public record CropProfile(String label, BigDecimal thresholdPercent, BigDecimal waterNeedFactor) {}

    private record Entry(CropProfile profile, List<String> names) {}

    private static final List<Entry> PROFILES = List.of(
            entry("Tomate", "35", "1.2", "tomate", "tomates", "tomato"),
            entry("Poivron", "35", "1.1", "poivron", "piment", "pepper"),
            entry("Pomme de terre", "35", "1.1", "pomme de terre", "pommes de terre", "patate", "potato"),
            entry("Maïs", "30", "1.1", "mais", "maize", "corn"),
            entry("Agrumes", "30", "0.9", "agrumes", "oranger", "orange", "citronnier", "citrus"),
            entry("Blé", "25", "0.8", "ble", "orge", "wheat", "barley"),
            entry("Olivier", "20", "0.6", "olivier", "oliviers", "olive"));

    private CropProfiles() {
    }

    private static Entry entry(String label, String threshold, String factor, String... names) {
        return new Entry(new CropProfile(label, new BigDecimal(threshold), new BigDecimal(factor)), List.of(names));
    }

    /** Profil de la culture, ou vide si la culture est absente ou inconnue. */
    public static Optional<CropProfile> find(String cropName) {
        if (cropName == null || cropName.isBlank()) {
            return Optional.empty();
        }
        String name = normalize(cropName);
        return PROFILES.stream()
                .filter(entry -> entry.names().stream()
                        .anyMatch(alias -> name.equals(alias) || name.startsWith(alias + " ")))
                .map(Entry::profile)
                .findFirst();
    }

    private static String normalize(String value) {
        String withoutAccents = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return withoutAccents.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}

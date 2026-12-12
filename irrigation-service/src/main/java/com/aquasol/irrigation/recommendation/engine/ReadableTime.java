package com.aquasol.irrigation.recommendation.engine;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Dates lisibles dans les textes de recommandation (ex. "2 Dec 07:00 UTC") au lieu du format ISO brut. */
public final class ReadableTime {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("d MMM HH:mm 'UTC'", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    private ReadableTime() {
    }

    public static String of(Instant instant) {
        return instant == null ? "unknown time" : FORMAT.format(instant);
    }
}

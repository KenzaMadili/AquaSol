package com.aquasol.notification.alert;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Transforme le champ metadata (JSON texte) en contexte lisible et SANS donnee sensible.
 * Defense en profondeur : meme si un producteur envoie un champ sensible par erreur, il n est pas expose.
 */
@Component
public class AlertContextMapper {

    static final int MAX_VALUE_LENGTH = 200;

    private static final Pattern SENSITIVE_KEY =
            Pattern.compile(".*(password|passwd|secret|token|apikey|api_key|authorization|credential|private).*",
                    Pattern.CASE_INSENSITIVE);

    private final JsonMapper jsonMapper;

    public AlertContextMapper(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /** @return le contexte filtre, ou une map vide si absent, vide ou illisible (jamais null) */
    public Map<String, String> toSummary(String metadataJson) {
        if (metadataJson == null || metadataJson.isBlank()) {
            return Map.of();
        }
        Map<?, ?> raw;
        try {
            raw = jsonMapper.readValue(metadataJson, Map.class);
        } catch (JacksonException ex) {
            return Map.of();
        }
        if (raw == null) {
            return Map.of();
        }
        Map<String, String> summary = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            String key = String.valueOf(entry.getKey());
            if (entry.getValue() == null || SENSITIVE_KEY.matcher(key).matches()) {
                continue;
            }
            String value = String.valueOf(entry.getValue());
            summary.put(key, value.length() > MAX_VALUE_LENGTH ? value.substring(0, MAX_VALUE_LENGTH) : value);
        }
        return summary;
    }
}

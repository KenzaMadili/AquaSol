package com.aquasol.notification.alert;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AlertContextMapperTest {

    private final AlertContextMapper mapper = new AlertContextMapper(JsonMapper.builder().build());

    @Test
    void returnsAnEmptyContextWhenMetadataIsAbsent() {
        assertThat(mapper.toSummary(null)).isEmpty();
        assertThat(mapper.toSummary("")).isEmpty();
        assertThat(mapper.toSummary("   ")).isEmpty();
    }

    @Test
    void returnsAnEmptyContextWhenMetadataIsUnreadable() {
        assertThat(mapper.toSummary("pas du json")).isEmpty();
        assertThat(mapper.toSummary("[1,2,3]")).isEmpty();
    }

    @Test
    void keepsHarmlessEntries() {
        assertThat(mapper.toSummary("{\"level\":\"12\",\"threshold\":\"20\"}"))
                .containsEntry("level", "12")
                .containsEntry("threshold", "20")
                .hasSize(2);
    }

    @Test
    void dropsSensitiveLookingKeys() {
        String json = "{\"level\":\"12\",\"dbPassword\":\"x\",\"API_TOKEN\":\"y\",\"secretLikeField\":\"z\","
                + "\"Authorization\":\"Bearer abc\"}";

        assertThat(mapper.toSummary(json)).containsOnlyKeys("level");
    }

    @Test
    void truncatesVeryLongValues() {
        String json = "{\"note\":\"" + "a".repeat(500) + "\"}";

        assertThat(mapper.toSummary(json).get("note")).hasSize(AlertContextMapper.MAX_VALUE_LENGTH);
    }
}

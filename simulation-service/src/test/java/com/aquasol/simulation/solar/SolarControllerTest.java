package com.aquasol.simulation.solar;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SolarController.class)
class SolarControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SolarSimulator simulator;

    @Test
    void currentReturnsLatestSolarReading() throws Exception {
        when(simulator.current()).thenReturn(new SolarReading("solar-1", 42L, 4_000, 1_000,
                Instant.parse("2026-11-07T12:00:00Z")));

        mockMvc.perform(get("/api/simulation/solar/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.systemId").value("solar-1"))
                .andExpect(jsonPath("$.powerWatts").value(4_000))
                .andExpect(jsonPath("$.availableEnergyWh").value(1_000))
                .andExpect(jsonPath("$.timestamp").value("2026-11-07T12:00:00Z"));
    }
}

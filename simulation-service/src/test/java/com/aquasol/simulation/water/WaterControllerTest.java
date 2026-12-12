
package com.aquasol.simulation.water;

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

@WebMvcTest(WaterController.class)
class WaterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WaterSimulator simulator;

    @Test
    void currentReturns200WithExpectedJson() throws Exception {
        when(simulator.current()).thenReturn(new WaterReading(
                "tank-1",
                Instant.parse("2026-11-04T10:15:00Z"),
                10_000,
                6420.5,
                64.2,
                5420.5,
                180.3
        ));

        mockMvc.perform(get("/api/simulation/water/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tankId").value("tank-1"))
                .andExpect(jsonPath("$.timestamp").value("2026-11-04T10:15:00Z"))
                .andExpect(jsonPath("$.levelLiters").value(6420.5))
                .andExpect(jsonPath("$.levelPercent").value(64.2))
                .andExpect(jsonPath("$.availableLiters").value(5420.5))
                .andExpect(jsonPath("$.consumptionLitersPerHour").value(180.3));
    }
}

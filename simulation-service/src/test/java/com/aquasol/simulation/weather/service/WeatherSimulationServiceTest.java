package com.aquasol.simulation.weather.service;

import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import com.aquasol.simulation.weather.generator.WeatherGenerator;
import com.aquasol.simulation.weather.messaging.WeatherEventPublisher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.util.Random;

class WeatherSimulationServiceTest {

    @Test
    void shouldGenerateWeatherAndPublishAnEvent() {
        WeatherGenerator generator = new WeatherGenerator(Clock.systemUTC(), new Random(42));
        WeatherEventPublisher publisher = mock(WeatherEventPublisher.class);
        WeatherSimulationService service = new WeatherSimulationService(generator, publisher);



        WeatherEventDTO result = service.generateAndPublish();

        assertNotNull(result);
        assertNotNull(result.generatedAt());
        verify(publisher, times(1)).publish(result);
    }
}

package com.aquasol.simulation.weather.service;

import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import com.aquasol.simulation.weather.generator.WeatherGenerator;
import com.aquasol.simulation.weather.messaging.WeatherEventPublisher;
import com.aquasol.simulation.weather.model.WeatherData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class WeatherSimulationService {

    private final WeatherGenerator weatherGenerator;
    private final WeatherEventPublisher eventPublisher;

    @Value("${aquasol.simulation.weather.enabled:true}")
    private boolean simulationEnabled;

    public WeatherSimulationService(WeatherGenerator weatherGenerator,
                                    WeatherEventPublisher eventPublisher) {
        this.weatherGenerator = weatherGenerator;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Creates one observation and publishes it for the Weather Service.
     */
    public WeatherEventDTO generateAndPublish() {
        WeatherData data = weatherGenerator.generate();

        WeatherEventDTO event = new WeatherEventDTO(
                data.scenario(),
                data.temperatureCelsius(),
                data.humidityPercent(),
                data.precipitationMm(),
                data.windSpeedKmh(),
                data.generatedAt()
        );

        eventPublisher.publish(event);
        return event;
    }

    /**
     * Runs repeatedly while enabled. Interval is configurable in application.properties.
     */
    @Scheduled(fixedDelayString = "${aquasol.simulation.weather.interval-ms:60000}")
    public void generateOnSchedule() {
        if (simulationEnabled) {
            generateAndPublish();
        }
    }
}

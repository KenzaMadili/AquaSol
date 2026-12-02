package com.aquasol.simulation.weather.service;

import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import com.aquasol.simulation.weather.generator.WeatherGenerator;
import com.aquasol.simulation.weather.messaging.WeatherEventPublisher;
import com.aquasol.simulation.weather.model.WeatherData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class WeatherSimulationService {

    private static final Logger log = LoggerFactory.getLogger(WeatherSimulationService.class);

    private final WeatherGenerator weatherGenerator;
    private final WeatherEventPublisher eventPublisher;
    private volatile WeatherEventDTO latest;

    @Value("${simulation.weather.enabled:true}")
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

        latest = event;
        eventPublisher.publish(event);
        return event;
    }

    public WeatherEventDTO latest() { return latest; }

    /**
     * Runs repeatedly while enabled. Interval is configurable in application.yml.
     */
    @Scheduled(fixedDelayString = "${simulation.weather.interval-ms:300000}")
    public void generateOnSchedule() {
        if (simulationEnabled) {
            try {
                generateAndPublish();
            } catch (AmqpException e) {
                log.warn("Could not publish weather data to RabbitMQ: {}", e.getMessage());
            }
        }
    }
}

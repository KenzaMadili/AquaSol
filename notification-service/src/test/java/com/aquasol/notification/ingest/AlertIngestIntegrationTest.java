package com.aquasol.notification.ingest;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aquasol.notification.alert.Alert;
import com.aquasol.notification.alert.AlertRepository;
import com.aquasol.notification.alert.AlertSeverity;
import com.aquasol.notification.alert.AlertType;
import com.aquasol.notification.support.TestTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Evenement -> listener -> service -> base H2, avec le vrai contexte Spring. RabbitMQ n est pas demarre :
 * l ecoute est desactivee et on remet le message au listener a la main (meme chemin que RabbitMQ).
 */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "spring.datasource.url=jdbc:h2:mem:notificationingest;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class AlertIngestIntegrationTest {

    @Autowired
    private AlertEventListener listener;
    @Autowired
    private AlertRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    private static Message event(String eventId, String type, String severity) {
        return new Message("""
                {"eventId":"%s","farmId":5,"sourceService":"water-service","alertType":"%s","severity":"%s",
                 "message":"Niveau d eau critique","occurredAt":"2026-11-20T10:00:00Z",
                 "metadata":{"levelPercent":"8","tankId":"tank-1"}}"""
                .formatted(eventId, type, severity).getBytes(UTF_8));
    }

    @Test
    void anEventCreatesAPersistedAlert() {
        listener.onMessage(event("evt-1", "WATER_LEVEL_CRITICAL", "CRITICAL"));

        assertThat(repository.findAll()).hasSize(1);
        Alert alert = repository.findAll().get(0);
        assertThat(alert.getEventId()).isEqualTo("evt-1");
        assertThat(alert.getFarmId()).isEqualTo(5L);
        assertThat(alert.getAlertType()).isEqualTo(AlertType.WATER_LEVEL_CRITICAL);
        assertThat(alert.getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(alert.getSourceService()).isEqualTo("water-service");
        assertThat(alert.getCreatedAt()).isNotNull();
        assertThat(alert.getMetadata()).contains("tank-1");
    }

    @Test
    void theSameEventDeliveredTwiceCreatesOnlyOneAlert() {
        listener.onMessage(event("evt-1", "WATER_LEVEL_CRITICAL", "CRITICAL"));
        listener.onMessage(event("evt-1", "WATER_LEVEL_CRITICAL", "CRITICAL"));

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void differentEventsCreateDifferentAlerts() {
        listener.onMessage(event("evt-1", "WATER_LEVEL_CRITICAL", "CRITICAL"));
        listener.onMessage(event("evt-2", "PUMP_ANOMALY", "WARNING"));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void anInvalidEventIsRejectedAndNothingIsSaved() {
        assertThatThrownBy(() -> listener.onMessage(event("evt-3", "TSUNAMI", "CRITICAL")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        assertThat(repository.count()).isZero();
    }
}

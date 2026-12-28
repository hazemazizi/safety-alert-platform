package com.safetyalert.alerts.seed;

import com.safetyalert.alerts.alert.AlertStatus;
import com.safetyalert.alerts.alert.AlertType;
import com.safetyalert.alerts.alert.Severity;
import com.safetyalert.alerts.event.AlertEvent;
import com.safetyalert.alerts.event.Outbox;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Invented alerts around Tunis over the last 14 days, with the events they would have caused. */
@Component
@Profile("seed")
class DemoAlerts {

    static final int COUNT = 30;
    private static final Duration PERIOD = Duration.ofDays(13);

    private record Place(String name, double lat, double lng) {
    }

    private record Incident(AlertType type, Severity severity, String description) {
    }

    private static final List<Place> PLACES = List.of(
            new Place("Avenue Habib Bourguiba", 36.8003, 10.1857), new Place("Le Bardo", 36.8092, 10.1345),
            new Place("Ariana", 36.8625, 10.1956), new Place("El Menzah", 36.8420, 10.1700),
            new Place("La Marsa", 36.8764, 10.3150), new Place("Le Kram", 36.8330, 10.3100),
            new Place("Ben Arous", 36.7531, 10.2189), new Place("La Manouba", 36.8080, 10.0972),
            new Place("Montfleury", 36.7880, 10.1700), new Place("Mégrine", 36.7690, 10.2330));

    private static final List<Incident> INCIDENTS = List.of(
            new Incident(AlertType.FIRE, Severity.HIGH, "Smoke coming from a building"),
            new Incident(AlertType.MEDICAL, Severity.CRITICAL, "Person unconscious on the pavement"),
            new Incident(AlertType.ACCIDENT, Severity.MEDIUM, "Two cars collided, road partly blocked"),
            new Incident(AlertType.MEDICAL, Severity.HIGH, "Elderly person fell and cannot stand up"),
            new Incident(AlertType.THREAT, Severity.HIGH, "Aggressive person threatening passers-by"),
            new Incident(AlertType.ACCIDENT, Severity.HIGH, "Scooter hit by a car, rider injured"),
            new Incident(AlertType.FIRE, Severity.CRITICAL, "Fire in a parked van"),
            new Incident(AlertType.OTHER, Severity.LOW, "Fallen tree across the street"));

    private final JdbcClient jdbc;
    private final Outbox outbox;

    DemoAlerts(JdbcClient jdbc, Outbox outbox) {
        this.jdbc = jdbc;
        this.outbox = outbox;
    }

    /** Returns false, and adds nothing, when this reporter already has alerts. */
    @Transactional
    public boolean insert(UUID reporterId, UUID responderId) {
        if (jdbc.sql("SELECT count(*) FROM alerts WHERE reporter_id = ?").param(reporterId)
                .query(Long.class).single() > 0) {
            return false;
        }
        Random random = new Random(42); // Always the same demo data.
        Instant now = Instant.now();
        for (int i = 0; i < COUNT; i++) {
            // From 13 days ago to half an hour ago, evenly spread with some noise.
            long minutesAgo = 30 + (COUNT - 1 - i) * PERIOD.toMinutes() / COUNT + random.nextInt(400) * (i < COUNT - 1 ? 1 : 0);
            Instant created = now.minus(Duration.ofMinutes(minutesAgo));
            Instant acknowledged = i >= COUNT - 5 ? null : created.plusSeconds(120 + random.nextInt(900));
            Instant resolved = i >= COUNT - 8 ? null : created.plusSeconds(1500 + random.nextInt(4500));
            insert(INCIDENTS.get(random.nextInt(INCIDENTS.size())), PLACES.get(i % PLACES.size()), random,
                    reporterId, responderId, created, acknowledged, resolved);
        }
        return true;
    }

    private void insert(Incident incident, Place place, Random random, UUID reporterId, UUID responderId,
                        Instant created, Instant acknowledged, Instant resolved) {
        UUID id = UUID.randomUUID();
        double lat = place.lat() + random.nextDouble(-0.004, 0.004);
        double lng = place.lng() + random.nextDouble(-0.004, 0.004);
        AlertStatus status = resolved != null ? AlertStatus.RESOLVED
                : acknowledged != null ? AlertStatus.ACKNOWLEDGED : AlertStatus.OPEN;
        jdbc.sql("""
                INSERT INTO alerts (id, type, severity, description, latitude, longitude, reporter_id, responder_id,
                                    status, created_at, acknowledged_at, resolved_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, incident.type().name(), incident.severity().name(),
                        incident.description() + ", " + place.name(), lat, lng, reporterId,
                        acknowledged == null ? null : responderId, status.name(), timestamp(created),
                        timestamp(acknowledged), timestamp(resolved))
                .update();

        outbox.add(new AlertEvent(id, incident.type(), incident.severity(), AlertStatus.OPEN, lat, lng,
                reporterId, null, created));
        if (acknowledged != null) {
            outbox.add(new AlertEvent(id, incident.type(), incident.severity(), AlertStatus.ACKNOWLEDGED, lat, lng,
                    reporterId, responderId, acknowledged));
        }
        if (resolved != null) {
            outbox.add(new AlertEvent(id, incident.type(), incident.severity(), AlertStatus.RESOLVED, lat, lng,
                    reporterId, responderId, resolved));
        }
    }

    private static Object timestamp(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}

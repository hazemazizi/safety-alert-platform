package com.safetyalert.analytics.event;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "alert_events")
class StoredEvent {

    /** Chosen by the sender. As the primary key, it makes storing the same event twice impossible. */
    @Id
    private UUID messageId;
    private UUID alertId;
    @Enumerated(EnumType.STRING)
    private AlertType type;
    @Enumerated(EnumType.STRING)
    private Severity severity;
    @Enumerated(EnumType.STRING)
    private AlertStatus status;
    private double latitude;
    private double longitude;
    private UUID reporterId;
    private UUID responderId;
    private Instant occurredAt;

    protected StoredEvent() {
    }

    StoredEvent(UUID messageId, AlertEvent event) {
        this.messageId = messageId;
        this.alertId = event.alertId();
        this.type = event.type();
        this.severity = event.severity();
        this.status = event.status();
        this.latitude = event.lat();
        this.longitude = event.lng();
        this.reporterId = event.reporterId();
        this.responderId = event.responderId();
        this.occurredAt = event.occurredAt();
    }
}

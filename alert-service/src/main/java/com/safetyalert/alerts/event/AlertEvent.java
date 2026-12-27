package com.safetyalert.alerts.event;

import com.safetyalert.alerts.alert.Alert;
import com.safetyalert.alerts.alert.AlertStatus;
import com.safetyalert.alerts.alert.AlertType;
import com.safetyalert.alerts.alert.Severity;
import java.time.Instant;
import java.util.UUID;

/** What other services are told when an alert is created, acknowledged or resolved. */
public record AlertEvent(UUID alertId, AlertType type, Severity severity, AlertStatus status, double lat, double lng,
                         UUID reporterId, UUID responderId, Instant occurredAt) {

    /** Describes the change that brought the alert to its current status. */
    public static AlertEvent from(Alert alert) {
        Instant occurredAt = switch (alert.getStatus()) {
            case OPEN -> alert.getCreatedAt();
            case ACKNOWLEDGED -> alert.getAcknowledgedAt();
            case RESOLVED -> alert.getResolvedAt();
        };
        return new AlertEvent(alert.getId(), alert.getType(), alert.getSeverity(), alert.getStatus(),
                alert.getLatitude(), alert.getLongitude(), alert.getReporterId(), alert.getResponderId(), occurredAt);
    }

    String routingKey() {
        return switch (status) {
            case OPEN -> "alert.created";
            case ACKNOWLEDGED -> "alert.acknowledged";
            case RESOLVED -> "alert.resolved";
        };
    }
}

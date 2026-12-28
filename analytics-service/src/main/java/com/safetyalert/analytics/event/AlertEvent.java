package com.safetyalert.analytics.event;

import java.time.Instant;
import java.util.UUID;

/** This service's own copy of the event that alert-service publishes. The status says what happened. */
record AlertEvent(UUID alertId, AlertType type, Severity severity, AlertStatus status, double lat, double lng,
                  UUID reporterId, UUID responderId, Instant occurredAt) {
}

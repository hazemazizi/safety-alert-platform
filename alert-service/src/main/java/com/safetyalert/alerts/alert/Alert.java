package com.safetyalert.alerts.alert;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Enumerated(EnumType.STRING)
    private AlertType type;
    @Enumerated(EnumType.STRING)
    private Severity severity;
    private String description;
    private double latitude;
    private double longitude;
    private UUID reporterId;
    private UUID responderId;
    @Enumerated(EnumType.STRING)
    private AlertStatus status;
    private Instant createdAt;
    private Instant acknowledgedAt;
    private Instant resolvedAt;

    protected Alert() {
    }

    public Alert(AlertType type, Severity severity, String description, double latitude, double longitude,
                 UUID reporterId) {
        this.type = type;
        this.severity = severity;
        this.description = description;
        this.latitude = latitude;
        this.longitude = longitude;
        this.reporterId = reporterId;
        this.status = AlertStatus.OPEN;
        this.createdAt = Instant.now();
    }

    void acknowledge(UUID responderId) {
        this.responderId = responderId;
        this.status = AlertStatus.ACKNOWLEDGED;
        this.acknowledgedAt = Instant.now();
    }

    void resolve() {
        this.status = AlertStatus.RESOLVED;
        this.resolvedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public AlertType getType() {
        return type;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getDescription() {
        return description;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public UUID getReporterId() {
        return reporterId;
    }

    public UUID getResponderId() {
        return responderId;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }
}

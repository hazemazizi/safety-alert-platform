package com.safetyalert.alerts.alert;

import com.safetyalert.alerts.triage.TriageSource;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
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
    /** One fact per line. */
    private String keyFacts;
    @Enumerated(EnumType.STRING)
    private TriageSource triageSource;
    @Enumerated(EnumType.STRING)
    private AlertType suggestedType;
    @Enumerated(EnumType.STRING)
    private Severity suggestedSeverity;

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

    /** What the triage suggested while the citizen wrote the report; the facts must already be checked. */
    public void recordTriage(TriageSource source, AlertType suggestedType, Severity suggestedSeverity,
                             List<String> facts) {
        this.triageSource = source;
        this.suggestedType = suggestedType;
        this.suggestedSeverity = suggestedSeverity;
        this.keyFacts = facts == null || facts.isEmpty() ? null : String.join("\n", facts);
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

    public List<String> getKeyFacts() {
        return keyFacts == null ? List.of() : List.of(keyFacts.split("\n"));
    }

    public TriageSource getTriageSource() {
        return triageSource;
    }

    public AlertType getSuggestedType() {
        return suggestedType;
    }

    public Severity getSuggestedSeverity() {
        return suggestedSeverity;
    }
}

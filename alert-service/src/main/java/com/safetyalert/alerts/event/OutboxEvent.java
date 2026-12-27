package com.safetyalert.alerts.event;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** An event that is saved but may not have reached RabbitMQ yet. */
@Entity
@Table(name = "outbox_events")
class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String routingKey;
    private String payload;
    private Instant createdAt;
    private Instant sentAt;

    protected OutboxEvent() {
    }

    OutboxEvent(String routingKey, String payload) {
        this.routingKey = routingKey;
        this.payload = payload;
        this.createdAt = Instant.now();
    }

    void markSent() {
        this.sentAt = Instant.now();
    }

    Long getId() {
        return id;
    }

    String getRoutingKey() {
        return routingKey;
    }

    String getPayload() {
        return payload;
    }
}

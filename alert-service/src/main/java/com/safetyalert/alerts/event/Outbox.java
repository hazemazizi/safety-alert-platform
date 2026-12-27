package com.safetyalert.alerts.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saves events next to the alert change, in the same transaction: either both are stored or neither is.
 * {@link OutboxPublisher} sends them to RabbitMQ afterwards.
 */
@Component
public class Outbox {

    private final OutboxRepository events;
    private final JsonMapper json;

    Outbox(OutboxRepository events, JsonMapper json) {
        this.events = events;
        this.json = json;
    }

    /** Fails when there is no transaction to join, because the event could then be saved without the change. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(AlertEvent event) {
        events.save(new OutboxEvent(event.routingKey(), json.writeValueAsString(event)));
    }
}

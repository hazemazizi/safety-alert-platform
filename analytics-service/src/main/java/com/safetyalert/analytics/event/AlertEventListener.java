package com.safetyalert.analytics.event;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/** Stores each alert event once. alert-service may send the same event again, with the same message id. */
@Component
class AlertEventListener {

    private static final Logger log = LoggerFactory.getLogger(AlertEventListener.class);

    private final StoredEventRepository events;

    AlertEventListener(StoredEventRepository events) {
        this.events = events;
    }

    @RabbitListener(id = "alert-events", queues = RabbitConfig.QUEUE)
    void store(AlertEvent event, @Header(AmqpHeaders.MESSAGE_ID) UUID messageId) {
        if (events.existsById(messageId)) {
            log.info("Skipped event {}: already stored", messageId);
            return;
        }
        events.save(new StoredEvent(messageId, event));
    }
}

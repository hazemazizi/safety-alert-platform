package com.safetyalert.alerts.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends events to RabbitMQ, only after the database commit: a change that is rolled back is never announced.
 * If RabbitMQ is down, the alert is still saved and the event is lost. Reporting an emergency matters more
 * than the statistics.
 */
@Component
class AlertEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AlertEventPublisher.class);

    private final RabbitTemplate rabbit;

    AlertEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void publish(AlertEvent event) {
        try {
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, event.routingKey(), event);
        } catch (AmqpException e) {
            log.error("Could not publish {} for alert {}", event.routingKey(), event.alertId(), e);
        }
    }
}

package com.safetyalert.alerts.event;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends waiting events to RabbitMQ in order, and marks each one sent only after RabbitMQ confirms it.
 * When RabbitMQ is down they stay in the table and the next run tries again.
 *
 * <p>If this service stops between the confirmation and the database commit, the event is sent a second time.
 * Consumers must therefore ignore a message id they have already handled.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final OutboxRepository events;
    private final RabbitTemplate rabbit;
    private boolean failing;

    OutboxPublisher(OutboxRepository events, RabbitTemplate rabbit) {
        this.events = events;
        this.rabbit = rabbit;
    }

    @Scheduled(initialDelayString = "${app.outbox.interval}", fixedDelayString = "${app.outbox.interval}")
    @Transactional
    public void publishWaiting() {
        for (OutboxEvent event : events.findTop100BySentAtIsNullOrderById()) {
            if (!send(event)) {
                return; // Later events wait too, so that they are never sent before this one.
            }
            event.markSent();
        }
    }

    private boolean send(OutboxEvent event) {
        String messageId = event.getMessageId().toString();
        Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(messageId)
                .build();
        CorrelationData correlation = new CorrelationData(messageId);
        try {
            rabbit.send(RabbitConfig.EXCHANGE, event.getRoutingKey(), message, correlation);
            CorrelationData.Confirm confirm =
                    correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return confirm.ack() ? succeeded() : failed("RabbitMQ refused the event: " + confirm.reason());
        } catch (AmqpException | ExecutionException | TimeoutException e) {
            return failed(e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failed("interrupted");
        }
    }

    /** Logs only when the state changes, not on every retry. */
    private boolean succeeded() {
        if (failing) {
            log.info("RabbitMQ is back, sending the waiting events");
        }
        failing = false;
        return true;
    }

    private boolean failed(String reason) {
        if (!failing) {
            log.warn("Cannot send events, will keep trying: {}", reason);
        }
        failing = true;
        return false;
    }
}

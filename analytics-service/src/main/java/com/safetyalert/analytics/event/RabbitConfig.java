package com.safetyalert.analytics.event;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** A message that still fails after the retries in application.yml goes to the dead-letter queue. */
@Configuration
class RabbitConfig {

    static final String EXCHANGE = "safetyalert.events";
    static final String QUEUE = "analytics.alert-events";
    static final String DEAD_LETTER_QUEUE = QUEUE + ".dlq";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    Queue alertEventsQueue() {
        // "" is the default exchange, which delivers to the queue named by the routing key.
        return QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding alertEventsBinding(Queue alertEventsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(alertEventsQueue).to(eventsExchange).with("alert.*");
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}

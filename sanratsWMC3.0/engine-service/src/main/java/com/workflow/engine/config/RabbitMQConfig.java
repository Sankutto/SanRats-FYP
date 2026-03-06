package com.workflow.engine.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Exchanges
    public static final String WORKFLOW_EVENTS_EXCHANGE = "workflow.events";
    public static final String VALIDATION_EVENTS_EXCHANGE = "validation.events";
    public static final String NOTIFICATION_EVENTS_EXCHANGE = "notification.events";

    // Queues for engine to receive results
    public static final String VALIDATION_RESULTS_QUEUE = "validation.results.engine";
    public static final String NOTIFICATION_STATUS_QUEUE = "notification.status.engine";

    @Bean
    public TopicExchange workflowEventsExchange() {
        return new TopicExchange(WORKFLOW_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange validationEventsExchange() {
        return new TopicExchange(VALIDATION_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange notificationEventsExchange() {
        return new TopicExchange(NOTIFICATION_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue validationResultsQueue() {
        return new Queue(VALIDATION_RESULTS_QUEUE, true);
    }

    @Bean
    public Queue notificationStatusQueue() {
        return new Queue(NOTIFICATION_STATUS_QUEUE, true);
    }

    @Bean
    public Binding validationResultsBinding(Queue validationResultsQueue, TopicExchange validationEventsExchange) {
        return BindingBuilder
                .bind(validationResultsQueue)
                .to(validationEventsExchange)
                .with("validation.result.#");
    }

    @Bean
    public Binding notificationStatusBinding(Queue notificationStatusQueue, TopicExchange notificationEventsExchange) {
        return BindingBuilder
                .bind(notificationStatusQueue)
                .to(notificationEventsExchange)
                .with("notification.status.#");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}

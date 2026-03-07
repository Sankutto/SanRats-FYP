package com.workflow.customengine.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    
    public static final String WORKFLOW_EVENTS_EXCHANGE = "workflow.events";
    public static final String VALIDATION_RESPONSE_QUEUE = "validation_response_queue";
    
    @Bean
    public TopicExchange workflowEventsExchange() {
        return new TopicExchange(WORKFLOW_EVENTS_EXCHANGE, true, false);
    }
    
    @Bean
    public Queue validationResponseQueue() {
        return QueueBuilder.durable(VALIDATION_RESPONSE_QUEUE).build();
    }
    
    @Bean
    public Binding validationResponseBinding() {
        return BindingBuilder
            .bind(validationResponseQueue())
            .to(workflowEventsExchange())
            .with("validation.response.*");
    }
    
    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
    
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}

package com.example.shop.common.messaging;

import com.example.shop.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Topics are declared in code so a fresh Kafka gets the right partition count.
 * KafkaAdmin (auto-configured) creates them on startup if missing.
 */
@Configuration
@EnableScheduling
public class MessagingConfig {

    private static final int PARTITIONS = 3;

    @Bean
    NewTopic orderEventsTopic() {
        return TopicBuilder.name(Topics.ORDER_EVENTS).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    NewTopic inventoryEventsTopic() {
        return TopicBuilder.name(Topics.INVENTORY_EVENTS).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    NewTopic paymentEventsTopic() {
        return TopicBuilder.name(Topics.PAYMENT_EVENTS).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    NewTopic orderEventsDlt() {
        return TopicBuilder.name(Topics.ORDER_EVENTS + KafkaErrorConfig.DLT_SUFFIX).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic inventoryEventsDlt() {
        return TopicBuilder.name(Topics.INVENTORY_EVENTS + KafkaErrorConfig.DLT_SUFFIX).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic paymentEventsDlt() {
        return TopicBuilder.name(Topics.PAYMENT_EVENTS + KafkaErrorConfig.DLT_SUFFIX).partitions(1).replicas(1).build();
    }
}

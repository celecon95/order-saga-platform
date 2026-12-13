package com.example.shop.common.messaging;

import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import tools.jackson.core.JacksonException;

/**
 * Shared Kafka error handling for every service:
 *  - transient failures: retried with exponential backoff (200ms, 400ms, 800ms, 1.6s)
 *  - permanent failures (unreadable message): no retry
 *  - retries exhausted: message is published to "<topic>.DLT" with exception headers,
 *    and the consumer moves on. Nothing is silently dropped.
 */
@Configuration
public class KafkaErrorConfig {

    public static final String DLT_SUFFIX = ".DLT";

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorConfig.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                // partition -1 = let Kafka choose, so the DLT doesn't need the same partition count
                (record, ex) -> new TopicPartition(record.topic() + DLT_SUFFIX, -1));

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(4);
        backOff.setInitialInterval(200L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(2_000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);

        // A malformed message will never parse, however often we retry it
        handler.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class);

        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Attempt {} failed for {} key={}: {}",
                        attempt, record.topic(), record.key(), rootCause(ex)));
        return handler;
    }

    private static String rootCause(Throwable ex) {
        Throwable t = ex;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
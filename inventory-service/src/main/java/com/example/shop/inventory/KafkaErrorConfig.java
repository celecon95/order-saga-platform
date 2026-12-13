package com.example.shop.inventory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaErrorConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorConfig.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        // Retry up to 5 times, 100 ms apart, then give up
        DefaultErrorHandler handler = new DefaultErrorHandler(new FixedBackOff(100L, 5));
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Attempt {} failed for order {}: {}", attempt, record.key(), rootCause(ex)));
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
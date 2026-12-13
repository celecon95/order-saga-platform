package com.example.shop.inventory;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.TimeZone;

/**
 * Containers are Spring beans, so Spring controls their lifecycle:
 * application beans (Kafka listeners, outbox relay) stop first, containers stop last.
 * Bonus: Spring caches the test context, so every integration test class in this
 * module reuses the same containers instead of starting new ones.
 */
@SpringBootTest
@Import(AbstractIntegrationTest.Containers.class)
abstract class AbstractIntegrationTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17");
        }

        @Bean
        @ServiceConnection
        KafkaContainer kafka() {
            return new KafkaContainer("apache/kafka:4.1.0");
        }
    }
}
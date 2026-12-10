package com.phokaia.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Integration test: starts the whole Spring application against real Postgres and Kafka
 * (Testcontainers). Fails if the database mapping, derived queries or Kafka config are broken.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}

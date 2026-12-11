package com.example.app.support;

import com.example.app.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Full application on a random port, backed by PostgreSQL in Testcontainers. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    // Set for every test, so they all share one application context (and one queue worker): Web
    // Push goes to a fake push service on localhost (FakePushService), and rate limits are off
    // (the tests register far more users from 127.0.0.1 than sign-up allows;
    // RateLimitIntegrationTest
    // turns them on for itself).
    properties = {
      "app.push.allow-http=true",
      "app.push.allowed-hosts=localhost",
      "app.rate-limits.enabled=false"
    })
@Import(TestcontainersConfiguration.class)
public @interface IntegrationTest {}

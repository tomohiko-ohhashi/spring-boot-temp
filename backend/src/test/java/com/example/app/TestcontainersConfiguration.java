package com.example.app;

import com.example.app.support.FakeExchangeRates;
import com.example.app.support.Mailbox;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18, Valkey, Mailpit, an S3-compatible store and an OpenID Connect provider in
 * Docker for tests: the same engines and migrations as production, emails that tests can open and
 * social logins that go all the way.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgresContainer() {
    return new PostgreSQLContainer(DockerImageName.parse("postgres:18"));
  }

  @Bean
  @ServiceConnection(name = "redis") // Valkey speaks the Redis protocol
  @SuppressWarnings("resource") // a bean: Spring stops it when the context closes
  GenericContainer<?> valkeyContainer() {
    return new GenericContainer<>(DockerImageName.parse("valkey/valkey:9.1-alpine"))
        .withExposedPorts(6379);
  }

  @Bean
  @SuppressWarnings("resource")
  GenericContainer<?> mailpitContainer() {
    return new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.35"))
        .withExposedPorts(1025, 8025);
  }

  /** Spring Boot has no service connection for SMTP, so point spring.mail at Mailpit by hand. */
  @Bean
  DynamicPropertyRegistrar mailProperties(GenericContainer<?> mailpitContainer) {
    return registry -> {
      registry.add("spring.mail.host", mailpitContainer::getHost);
      registry.add("spring.mail.port", () -> mailpitContainer.getMappedPort(1025));
    };
  }

  /** SeaweedFS, an S3-compatible store, in place of Amazon S3. */
  @Bean
  @SuppressWarnings("resource")
  GenericContainer<?> storageContainer() {
    return new GenericContainer<>(DockerImageName.parse("chrislusf/seaweedfs:4.57"))
        .withCommand("server", "-s3", "-dir=/data", "-ip.bind=0.0.0.0")
        .withExposedPorts(8333)
        .waitingFor(Wait.forHttp("/healthz").forPort(8333));
  }

  @Bean
  DynamicPropertyRegistrar storageProperties(GenericContainer<?> storageContainer) {
    return registry ->
        registry.add(
            "app.storage.endpoint",
            () ->
                "http://"
                    + storageContainer.getHost()
                    + ":"
                    + storageContainer.getMappedPort(8333));
  }

  /**
   * A mock OpenID Connect provider for the social login (auth.SocialLogin); its login form takes
   * any user name and the claims to send ({@link com.example.app.support.MockOidc}).
   */
  @Bean
  @SuppressWarnings("resource")
  GenericContainer<?> oidcContainer() {
    return new GenericContainer<>(DockerImageName.parse("ghcr.io/navikt/mock-oauth2-server:8.0.1"))
        .withEnv("JSON_CONFIG", "{\"interactiveLogin\": true}")
        .withExposedPorts(8080)
        .waitingFor(Wait.forHttp("/default/.well-known/openid-configuration").forPort(8080));
  }

  @Bean
  DynamicPropertyRegistrar oidcProperties(GenericContainer<?> oidcContainer) {
    return registry ->
        registry.add(
            "app.social.oidc.issuer-uri",
            () ->
                "http://"
                    + oidcContainer.getHost()
                    + ":"
                    + oidcContainer.getMappedPort(8080)
                    + "/default");
  }

  /** A local stand-in for the exchange rate API (integration.exchangerate). */
  @Bean(destroyMethod = "close")
  FakeExchangeRates fakeExchangeRates() {
    return new FakeExchangeRates();
  }

  @Bean
  DynamicPropertyRegistrar exchangeRateProperties(FakeExchangeRates fakeExchangeRates) {
    return registry ->
        registry.add(
            "spring.http.serviceclient.exchange-rates.base-url", fakeExchangeRates::baseUrl);
  }

  @Bean
  Mailbox mailbox(GenericContainer<?> mailpitContainer) {
    return new Mailbox(
        "http://" + mailpitContainer.getHost() + ":" + mailpitContainer.getMappedPort(8025));
  }
}

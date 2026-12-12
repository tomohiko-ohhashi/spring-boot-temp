package com.example.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.app.support.ApiClient;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The production database setup: Flyway migrates as the schema owner and creates {@code
 * app_runtime} (db/roles), and the application runs as that role with read/write but no DDL.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RuntimeRoleTest {

  static final String APP_USER = "app_runtime";
  static final String APP_PASSWORD = "FirstPassword123";

  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(DockerImageName.parse("postgres:18"));

  static {
    POSTGRES.start();
  }

  @DynamicPropertySource
  static void databaseAsInProduction(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", () -> APP_USER);
    registry.add("spring.datasource.password", () -> APP_PASSWORD);
    registry.add("spring.flyway.user", POSTGRES::getUsername);
    registry.add("spring.flyway.password", POSTGRES::getPassword);
    // Same locations as application-prod.yaml, plus the demo users so we can log in.
    registry.add(
        "spring.flyway.locations",
        () -> "classpath:db/migration,classpath:db/roles,classpath:db/seed");
    registry.add("spring.flyway.placeholders.app_user", () -> APP_USER);
    registry.add("spring.flyway.placeholders.app_password", () -> APP_PASSWORD);
    registry.add("spring.docker.compose.enabled", () -> "false");
  }

  @Autowired JdbcClient jdbc;

  @Value("${app.terms.version}")
  String termsVersion;

  @Value("${local.server.port}")
  int port;

  @Test
  void theApplicationRunsAsTheRuntimeRole() {
    assertThat(jdbc.sql("select current_user").query(String.class).single()).isEqualTo(APP_USER);

    // Sessions (Spring Session JDBC) and app tables both work.
    ApiClient client = new ApiClient(port);
    assertThat(client.login("user@example.com", "user-password").status()).isEqualTo(200);
    assertThat(client.post("/api/notes", Map.of("title", "t", "body", "b")).status())
        .isEqualTo(201);
  }

  @Test
  void theRuntimeRoleCannotChangeTheSchema() {
    assertThatThrownBy(() -> jdbc.sql("create table hacked (id int)").update())
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() -> jdbc.sql("drop table notes").update())
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("must be owner");
    assertThatThrownBy(
            () -> jdbc.sql("select count(*) from flyway_schema_history").query(Long.class).single())
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
  }

  @Test
  void aNewPasswordTakesEffectOnTheNextStartup() throws SQLException {
    String newPassword = "SecondPassword456";
    Flyway.configure()
        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        .locations("classpath:db/migration", "classpath:db/roles", "classpath:db/seed")
        .placeholders(
            Map.of(
                "app_user", APP_USER, "app_password", newPassword, "terms_version", termsVersion))
        .load()
        .migrate();

    try (var connection =
        DriverManager.getConnection(POSTGRES.getJdbcUrl(), APP_USER, newPassword)) {
      assertThat(connection.isValid(1)).isTrue();
    }
    assertThatThrownBy(
            () -> DriverManager.getConnection(POSTGRES.getJdbcUrl(), APP_USER, APP_PASSWORD))
        .isInstanceOf(SQLException.class);

    // Put it back for the other tests in this class.
    Flyway.configure()
        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        .locations("classpath:db/migration", "classpath:db/roles", "classpath:db/seed")
        .placeholders(
            Map.of(
                "app_user", APP_USER, "app_password", APP_PASSWORD, "terms_version", termsVersion))
        .load()
        .migrate();
  }
}

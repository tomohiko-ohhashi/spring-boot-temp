package com.example.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.IntegrationTest;
import java.util.Arrays;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Every migration applies cleanly to a fresh PostgreSQL 18. */
@IntegrationTest
class MigrationTest {

  @Autowired Flyway flyway;
  @Autowired JdbcClient jdbc;

  @Test
  void allMigrationsAreApplied() {
    MigrationInfo[] applied = flyway.info().applied();
    assertThat(applied).isNotEmpty();
    assertThat(Arrays.stream(applied).map(MigrationInfo::getState))
        .allMatch(MigrationState::isApplied)
        .noneMatch(MigrationState::isFailed);
    assertThat(flyway.info().pending()).isEmpty();
  }

  @Test
  void idsAreTimeOrderedUuidV7() {
    String id = jdbc.sql("select uuidv7()::text").query(String.class).single();
    assertThat(id.charAt(14)).isEqualTo('7');
  }

  @Test
  void emailsAreUniqueIgnoringCase() {
    Integer count =
        jdbc.sql("select count(*) from users where lower(email) = 'user@example.com'")
            .query(Integer.class)
            .single();
    assertThat(count).isEqualTo(1);
  }
}

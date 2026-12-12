package com.example.app.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.IntegrationTest;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The "replica" is the same test database, reached through the second pool. */
@IntegrationTest
@Import(ReadReplicaIntegrationTest.ReplicaUrl.class)
class ReadReplicaIntegrationTest {

  @Autowired DataSource dataSource;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager transactionManager;

  @Test
  void readOnlyTransactionsUseTheReplicaPool() {
    assertThat(dataSource).isInstanceOf(ReadReplicaConfig.ReadWriteDataSource.class);

    TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
    readOnly.setReadOnly(true);
    String onReplica = readOnly.execute(status -> applicationName());
    assertThat(onReplica).isEqualTo("backend-read");

    TransactionTemplate readWrite = new TransactionTemplate(transactionManager);
    String onPrimary = readWrite.execute(status -> applicationName());
    assertThat(onPrimary).isNotEqualTo("backend-read");
  }

  private String applicationName() {
    return jdbc.queryForObject("SELECT current_setting('application_name')", String.class);
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class ReplicaUrl {
    @Bean
    DynamicPropertyRegistrar replicaUrl(PostgreSQLContainer postgresContainer) {
      return registry -> registry.add("app.datasource.read-url", postgresContainer::getJdbcUrl);
    }
  }
}

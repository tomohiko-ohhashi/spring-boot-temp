package com.example.app.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.util.StringUtils;

/**
 * Sends read-only transactions to a read replica when {@code app.datasource.read-url} (env {@code
 * DB_READ_URL}) is set; without it nothing changes.
 *
 * <p>Spring Boot still builds the usual connection pool, so service connections, Flyway and the
 * {@code spring.datasource.hikari.*} settings keep working. This wraps it: a {@code readOnly =
 * true} transaction gets a connection from a second pool on the replica (same user and settings),
 * everything else from the primary.
 *
 * <p>Replicas lag by a few milliseconds. A read right after a write in another request can miss
 * that write, so keep {@code readOnly = true} for reads that can tolerate it, and read
 * right-after-write data in the writing transaction itself.
 */
@Configuration(proxyBeanMethods = false)
class ReadReplicaConfig {

  @Bean
  static BeanPostProcessor readReplicaDataSource(Environment environment) {
    return new BeanPostProcessor() {
      @Override
      public Object postProcessAfterInitialization(Object bean, String beanName) {
        String readUrl = environment.getProperty("app.datasource.read-url");
        if (bean instanceof HikariDataSource primary && StringUtils.hasText(readUrl)) {
          return new ReadWriteDataSource(primary, replicaOf(primary, readUrl));
        }
        return bean;
      }
    };
  }

  private static HikariDataSource replicaOf(HikariDataSource primary, String readUrl) {
    HikariConfig config = new HikariConfig();
    primary.copyStateTo(config);
    // The application name shows in pg_stat_activity, so replica connections are easy to tell
    // apart. It goes in the URL: copyStateTo shares the driver properties with the primary.
    config.setJdbcUrl(
        readUrl + (readUrl.contains("?") ? "&" : "?") + "ApplicationName=backend-read");
    config.setPoolName("replica");
    config.setReadOnly(true);
    return new HikariDataSource(config);
  }

  /** Both pools behind one DataSource; closing it closes both. */
  static final class ReadWriteDataSource extends LazyConnectionDataSourceProxy
      implements AutoCloseable {

    private final HikariDataSource primary;
    private final HikariDataSource replica;

    ReadWriteDataSource(HikariDataSource primary, HikariDataSource replica) {
      super(primary);
      setReadOnlyDataSource(replica);
      this.primary = primary;
      this.replica = replica;
    }

    @Override
    public void close() {
      replica.close();
      primary.close();
    }
  }
}

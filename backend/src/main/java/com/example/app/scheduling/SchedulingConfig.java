package com.example.app.scheduling;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on {@code @Scheduled} methods (cleanups, the task queue worker) and ShedLock.
 *
 * <p>Every backend instance runs the scheduler. A method with {@code @SchedulerLock(name = "...")}
 * runs on only one of them at a time: the first to take the row in the {@code shedlock} table wins,
 * the others skip that turn. {@code lockAtMostFor} frees the lock if an instance dies in the
 * middle; keep it well above the job's longest run. {@code lockAtLeastFor} (1 minute) keeps a quick
 * job from running twice when the instances' clocks fire a few seconds apart. The queue worker has
 * no lock on purpose: every instance takes tasks, and SKIP LOCKED keeps them apart.
 *
 * <p>{@code app.scheduling.enabled=false} (the batch profile) turns all of it off, so a batch task
 * runs its one job and nothing else.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty(name = "app.scheduling.enabled", matchIfMissing = true)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M", defaultLockAtLeastFor = "PT1M")
class SchedulingConfig {

  @Bean
  LockProvider lockProvider(DataSource dataSource) {
    return new JdbcTemplateLockProvider(
        JdbcTemplateLockProvider.Configuration.builder()
            .withJdbcTemplate(new JdbcTemplate(dataSource))
            .usingDbTime() // the database's clock, not each instance's
            .build());
  }
}

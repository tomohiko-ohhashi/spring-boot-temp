package com.example.app.queue;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The task queue ({@code app.queue.*}).
 *
 * @param pollDelay pause between polls of each worker
 * @param batchSize at most this many tasks per poll, one transaction each
 * @param maxAttempts after this many failed runs a task is kept as failed and not retried
 * @param firstRetry wait after the first failure; doubles each time
 * @param maxRetry the longest wait between two runs
 * @param failedRetention failed tasks are deleted after this long
 */
@ConfigurationProperties("app.queue")
public record QueueProperties(
    @DefaultValue("1s") Duration pollDelay,
    @DefaultValue("20") int batchSize,
    @DefaultValue("8") int maxAttempts,
    @DefaultValue("10s") Duration firstRetry,
    @DefaultValue("1h") Duration maxRetry,
    @DefaultValue("30d") Duration failedRetention) {

  /** The wait before run number {@code attempts + 1}: 10 s, 20 s, 40 s, ... up to maxRetry. */
  Duration retryDelay(int attempts) {
    Duration delay = firstRetry.multipliedBy(1L << Math.min(attempts, 20));
    return delay.compareTo(maxRetry) > 0 ? maxRetry : delay;
  }
}

package com.example.app.queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.app.storage.StorageCleanup;
import com.example.app.support.IntegrationTest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The worker runs on its schedule (every second) during these tests, as it does in production. */
@IntegrationTest
class TaskQueueIntegrationTest {

  private static final Duration WAIT = Duration.ofSeconds(15);

  @Autowired TaskQueue queue;
  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate transaction;

  @Test
  void aTaskRunsAndIsRemoved() {
    UUID id = add("storage.delete-object", new StorageCleanup.ObjectKey("users/nobody/missing"));

    await().atMost(WAIT).until(() -> row(id).isEmpty()); // deleting a missing key succeeds
  }

  @Test
  void aTaskAddedInARolledBackTransactionNeverExists() {
    String type = "test.rolled-back-" + UUID.randomUUID();
    transaction.executeWithoutResult(status -> {
      queue.add(type, Map.of());
      status.setRollbackOnly();
    });

    assertThat(
            jdbc.queryForObject("SELECT count(*) FROM task_queue WHERE type = ?", Long.class, type))
        .isZero();
  }

  @Test
  void aFailingTaskIsRetriedLaterThenKeptAsFailed() {
    // The handler refuses a prefix that is not a folder.
    UUID id = add("storage.delete-prefix", new StorageCleanup.Prefix("users"));

    await().atMost(WAIT).until(() -> attempts(id) == 1);
    Map<String, Object> retried = row(id).getFirst();
    assertThat(retried.get("failed_at")).isNull();
    assertThat((String) retried.get("last_error")).contains("Not a folder: users");
    assertThat(((Timestamp) retried.get("run_at")).toInstant())
        .isAfter(Instant.now().plusSeconds(5)); // the first retry waits 10 seconds

    // Jump to the last attempt.
    jdbc.update("UPDATE task_queue SET run_at = now(), attempts = 7 WHERE id = ?", id);
    await().atMost(WAIT).until(() -> row(id).getFirst().get("failed_at") != null);
    assertThat(attempts(id)).isEqualTo(8);
  }

  @Test
  void aTaskWithoutAHandlerFailsAtOnce() {
    UUID id = add("test.no-such-handler", Map.of());

    await().atMost(WAIT).until(() -> row(id).getFirst().get("failed_at") != null);
    assertThat(attempts(id)).isEqualTo(1);
  }

  /** SKIP LOCKED: a task someone else holds does not block the tasks behind it. */
  @Test
  void aLockedTaskIsSkippedNotWaitedFor() throws InterruptedException {
    UUID held = add("test.no-such-handler", Map.of());
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    Thread holder =
        Thread.ofVirtual()
            .start(() ->
                transaction.executeWithoutResult(status -> {
                  jdbc.queryForList("SELECT id FROM task_queue WHERE id = ? FOR UPDATE", held);
                  locked.countDown();
                  awaitQuietly(release);
                }));
    assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

    UUID behind = add("storage.delete-object", new StorageCleanup.ObjectKey("users/x/missing"));
    await().atMost(WAIT).until(() -> row(behind).isEmpty());
    assertThat(attempts(held)).isZero();

    release.countDown();
    holder.join();
    await().atMost(WAIT).until(() -> row(held).getFirst().get("failed_at") != null);
  }

  private UUID add(String type, Object payload) {
    return queue.add(type, payload);
  }

  private List<Map<String, Object>> row(UUID id) {
    return jdbc.queryForList("SELECT * FROM task_queue WHERE id = ?", id);
  }

  private int attempts(UUID id) {
    return (Integer) row(id).getFirst().get("attempts");
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      if (!latch.await(30, TimeUnit.SECONDS)) {
        throw new IllegalStateException("The test never released the lock");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}

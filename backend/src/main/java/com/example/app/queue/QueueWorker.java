package com.example.app.queue;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs queued tasks. Every instance polls; {@code FOR UPDATE SKIP LOCKED} gives each task to one of
 * them. A task runs in a transaction that also deletes its row, so the work and its removal commit
 * together. If the instance dies halfway, the transaction rolls back and another worker runs the
 * task again (hence: handlers must be safe to repeat).
 *
 * <p>The row stays locked while the handler runs, so keep handlers short (seconds). Longer work
 * belongs in a Spring Batch job.
 */
@Component
class QueueWorker {

  private static final Logger log = LoggerFactory.getLogger(QueueWorker.class);
  private static final int MAX_ERROR_LENGTH = 2000;
  static final String TASK_OBSERVATION = "app.queue.task";

  private final TaskQueueMapper tasks;
  private final Map<String, TaskHandler<?>> handlers;
  private final JsonMapper json;
  private final TransactionTemplate transaction;
  private final QueueProperties properties;
  private final Clock clock;
  private final ObservationRegistry observations;

  QueueWorker(
      TaskQueueMapper tasks,
      List<TaskHandler<?>> handlers,
      JsonMapper json,
      TransactionTemplate transaction,
      QueueProperties properties,
      Clock clock,
      ObservationRegistry observations) {
    this.tasks = tasks;
    this.handlers = byType(handlers);
    this.json = json;
    this.transaction = transaction;
    this.properties = properties;
    this.clock = clock;
    this.observations = observations;
  }

  @Scheduled(
      fixedDelayString = "${app.queue.poll-delay:1s}",
      initialDelayString = "${app.queue.poll-delay:1s}")
  void poll() {
    for (int i = 0; i < properties.batchSize(); i++) {
      if (!runNext()) {
        return;
      }
    }
  }

  /** Runs the next due task, if there is one. */
  boolean runNext() {
    Boolean ran =
        transaction.execute(status -> {
          Optional<QueuedTask> next = tasks.lockNextDue();
          if (next.isEmpty()) {
            return false;
          }
          QueuedTask task = next.get();
          // The handler's own changes roll back to here if it fails; the bookkeeping stays.
          Object savepoint = status.createSavepoint();
          try {
            run(task);
            tasks.delete(task.id());
          } catch (RuntimeException e) {
            status.rollbackToSavepoint(savepoint);
            failed(task, e);
          }
          return true;
        });
    return Boolean.TRUE.equals(ran);
  }

  private void run(QueuedTask task) {
    TaskHandler<?> handler = handlers.get(task.type());
    if (handler == null) {
      throw new UnknownTaskException(task.type());
    }
    // One trace and one timer per task ("app.queue.task", tagged with its type); the polling
    // around it is not traced (QueueObservations).
    Observation.createNotStarted(TASK_OBSERVATION, observations)
        .contextualName("task " + task.type())
        .lowCardinalityKeyValue("task.type", task.type())
        .observe(() -> handle(handler, task.payload()));
  }

  private <T> void handle(TaskHandler<T> handler, String payload) {
    handler.handle(json.readValue(payload, handler.payloadType()));
  }

  private void failed(QueuedTask task, RuntimeException e) {
    String error = describe(e);
    int attempts = task.attempts() + 1;
    if (e instanceof UnknownTaskException || attempts >= properties.maxAttempts()) {
      log.error(
          "Task {} ({}) failed for good after {} attempts", task.id(), task.type(), attempts, e);
      tasks.markFailed(task.id(), error);
    } else {
      Duration delay = properties.retryDelay(task.attempts());
      log.warn(
          "Task {} ({}) failed (attempt {}); trying again in {}",
          task.id(),
          task.type(),
          attempts,
          delay,
          e);
      tasks.retryLater(task.id(), error, delay);
    }
  }

  /** Failed tasks are kept for a while to look into, then dropped. */
  @Scheduled(cron = "0 41 3 * * *")
  @SchedulerLock(name = "task-queue-cleanup")
  void deleteOldFailures() {
    int deleted = tasks.deleteFailedBefore(clock.instant().minus(properties.failedRetention()));
    if (deleted > 0) {
      log.info("Deleted {} failed tasks older than {}", deleted, properties.failedRetention());
    }
  }

  private static Map<String, TaskHandler<?>> byType(List<TaskHandler<?>> handlers) {
    Map<String, TaskHandler<?>> byType = new HashMap<>();
    for (TaskHandler<?> handler : handlers) {
      TaskHandler<?> other = byType.put(handler.type(), handler);
      if (other != null) {
        throw new IllegalStateException(
            "Two TaskHandlers for type " + handler.type() + ": " + other + " and " + handler);
      }
    }
    return Map.copyOf(byType);
  }

  private static String describe(RuntimeException e) {
    String text = e.getClass().getName() + ": " + e.getMessage();
    return text.length() > MAX_ERROR_LENGTH ? text.substring(0, MAX_ERROR_LENGTH) : text;
  }

  private static final class UnknownTaskException extends RuntimeException {
    UnknownTaskException(String type) {
      super("No TaskHandler for type " + type);
    }
  }
}

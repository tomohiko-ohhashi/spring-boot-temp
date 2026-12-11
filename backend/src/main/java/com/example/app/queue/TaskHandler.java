package com.example.app.queue;

/**
 * Runs one type of task. Make it a Spring bean and {@link TaskQueue#add} tasks of its type.
 *
 * <p>A task can run more than once (a crash after the work but before the commit, or a retry after
 * a timeout), so make {@link #handle} safe to repeat: deleting something already gone is fine,
 * sending an email twice is not, so check first or use an idempotency key.
 *
 * @param <T> the payload, stored as JSON (a record works well)
 */
public interface TaskHandler<T> {

  /** The type it runs, such as {@code storage.delete-prefix}. Unique across handlers. */
  String type();

  Class<T> payloadType();

  /**
   * Does the work. Runs inside the worker's transaction: database changes made here commit with the
   * task's removal, or roll back if this throws. Throw to retry later.
   */
  void handle(T payload);
}

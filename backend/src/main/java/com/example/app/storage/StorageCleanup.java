package com.example.app.storage;

import com.example.app.queue.TaskHandler;
import com.example.app.queue.TaskQueue;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

/**
 * Deletes files through the task queue, so a delete is never lost: the task is saved in the same
 * transaction as the row it belongs to, and retried until storage answers. Deleting something that
 * is already gone succeeds, so a task that runs twice does no harm.
 */
@Service
public class StorageCleanup {

  static final String DELETE_OBJECT = "storage.delete-object";
  static final String DELETE_PREFIX = "storage.delete-prefix";

  private final TaskQueue queue;

  StorageCleanup(TaskQueue queue) {
    this.queue = queue;
  }

  /** Deletes one object after the current transaction commits. */
  public void deleteLater(String key) {
    queue.add(DELETE_OBJECT, new ObjectKey(key));
  }

  /** Deletes every object under {@code prefix} (a folder ending in "/") after the commit. */
  public void deletePrefixLater(String prefix) {
    if (!prefix.endsWith("/") || prefix.length() < 2) {
      throw new IllegalArgumentException("Not a folder: " + prefix); // never the whole bucket
    }
    queue.add(DELETE_PREFIX, new Prefix(prefix));
  }

  /** Payload of {@value #DELETE_OBJECT}. */
  public record ObjectKey(String key) {}

  /** Payload of {@value #DELETE_PREFIX}. */
  public record Prefix(String prefix) {}

  @Component
  static class DeleteObject implements TaskHandler<ObjectKey> {

    private final ObjectStorage storage;

    DeleteObject(ObjectStorage storage) {
      this.storage = storage;
    }

    @Override
    public String type() {
      return DELETE_OBJECT;
    }

    @Override
    public Class<ObjectKey> payloadType() {
      return ObjectKey.class;
    }

    @Override
    public void handle(ObjectKey payload) {
      storage.delete(payload.key());
    }
  }

  @Component
  static class DeletePrefix implements TaskHandler<Prefix> {

    private final ObjectStorage storage;

    DeletePrefix(ObjectStorage storage) {
      this.storage = storage;
    }

    @Override
    public String type() {
      return DELETE_PREFIX;
    }

    @Override
    public Class<Prefix> payloadType() {
      return Prefix.class;
    }

    @Override
    public void handle(Prefix payload) {
      if (!payload.prefix().endsWith("/") || payload.prefix().length() < 2) {
        throw new IllegalArgumentException("Not a folder: " + payload.prefix());
      }
      storage.deletePrefix(payload.prefix());
    }
  }
}

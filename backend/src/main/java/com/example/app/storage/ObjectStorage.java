package com.example.app.storage;

import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;

/**
 * Stores and reads files in one bucket. Callers choose the keys; keep user input (file names) out
 * of them, so a key can never point somewhere unexpected.
 *
 * <p>The bucket is private: the browser never talks to storage. Uploads and downloads go through
 * the API, which checks who may see what (see the attachment package). For very large files, switch
 * to presigned URLs; the README explains what changes.
 */
@Service
public class ObjectStorage {

  private static final Logger log = LoggerFactory.getLogger(ObjectStorage.class);

  /** DeleteObjects takes at most this many keys per call. */
  private static final int DELETE_BATCH = 1000;

  private final S3Client s3;
  private final StorageProperties properties;

  ObjectStorage(S3Client s3, StorageProperties properties) {
    this.s3 = s3;
    this.properties = properties;
  }

  /** Streams {@code length} bytes to {@code key}, replacing whatever was there. */
  public void put(String key, InputStream content, long length, String contentType) {
    s3.putObject(
        request -> request.bucket(properties.bucket()).key(key).contentType(contentType),
        RequestBody.fromInputStream(content, length));
  }

  /** Opens an object for reading; close the stream when done. */
  public InputStream open(String key) {
    return s3.getObject(request -> request.bucket(properties.bucket()).key(key));
  }

  public void delete(String key) {
    s3.deleteObject(request -> request.bucket(properties.bucket()).key(key));
  }

  /**
   * Every object under {@code prefix}, page by page as it is iterated (S3 lists 1,000 keys per
   * request), so a large bucket is never held in memory.
   */
  public Iterable<StoredObject> list(String prefix) {
    ListObjectsV2Iterable pages =
        s3.listObjectsV2Paginator(request -> request.bucket(properties.bucket()).prefix(prefix));
    return () ->
        pages.contents().stream()
            .map(object -> new StoredObject(object.key(), object.lastModified()))
            .iterator();
  }

  /** A key and when it was written. */
  public record StoredObject(String key, Instant lastModified) {}

  /** Deletes these objects (any number; sent in batches of 1,000). */
  public void deleteAll(Collection<String> keys) {
    List<ObjectIdentifier> batch = new ArrayList<>();
    for (String key : keys) {
      batch.add(ObjectIdentifier.builder().key(key).build());
      if (batch.size() == DELETE_BATCH) {
        deleteBatch(batch);
        batch.clear();
      }
    }
    if (!batch.isEmpty()) {
      deleteBatch(batch);
    }
  }

  /** Deletes every object whose key starts with {@code prefix} (a user's or a note's folder). */
  public void deletePrefix(String prefix) {
    ListObjectsV2Iterable pages =
        s3.listObjectsV2Paginator(request -> request.bucket(properties.bucket()).prefix(prefix));
    List<ObjectIdentifier> batch = new ArrayList<>();
    for (S3Object object : pages.contents()) {
      batch.add(ObjectIdentifier.builder().key(object.key()).build());
      if (batch.size() == DELETE_BATCH) {
        deleteBatch(batch);
        batch.clear();
      }
    }
    if (!batch.isEmpty()) {
      deleteBatch(batch);
    }
  }

  private void deleteBatch(List<ObjectIdentifier> keys) {
    s3.deleteObjects(request ->
        request
            .bucket(properties.bucket())
            .delete(Delete.builder().objects(keys).quiet(true).build()));
  }

  /** Local development and tests: make the bucket if it is not there yet. */
  @EventListener(ApplicationReadyEvent.class)
  void createBucketIfAsked() {
    if (!properties.createBucket()) {
      return;
    }
    try {
      s3.headBucket(request -> request.bucket(properties.bucket()));
    } catch (NoSuchBucketException e) {
      s3.createBucket(request -> request.bucket(properties.bucket()));
      log.info("Created bucket {}", properties.bucket());
    } catch (SdkException e) {
      // Everything else still works; only attachments fail until storage is there.
      log.warn(
          "File storage at {} is not reachable, so attachments will fail. Is it running?"
              + " Try: docker compose up -d",
          properties.endpoint(),
          e);
    }
  }
}

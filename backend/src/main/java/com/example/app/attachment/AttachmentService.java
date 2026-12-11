package com.example.app.attachment;

import com.example.app.attachment.AttachmentDtos.AttachmentListResponse;
import com.example.app.attachment.AttachmentDtos.AttachmentResponse;
import com.example.app.common.ConflictException;
import com.example.app.common.InvalidFieldException;
import com.example.app.common.NotFoundException;
import com.example.app.note.NoteDeletedEvent;
import com.example.app.note.NoteService;
import com.example.app.settings.Setting;
import com.example.app.settings.Settings;
import com.example.app.storage.ObjectStorage;
import com.example.app.storage.StorageCleanup;
import com.example.app.user.UserDeletedEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Attachments of a user's own notes. The file goes to object storage first and the row is written
 * after it, so a row always has its file; if the row cannot be written, the file is removed again.
 * Files of deleted rows are removed through the task queue ({@link StorageCleanup}), which keeps
 * trying until storage answers. Anything still left over (a crash between the upload and the row)
 * is swept up by the orphanFiles batch job.
 */
@Service
public class AttachmentService {

  private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);

  private final AttachmentMapper attachments;
  private final NoteService notes;
  private final ObjectStorage storage;
  private final StorageCleanup cleanup;
  private final AttachmentProperties properties;
  private final TransactionTemplate transaction;
  private final Settings settings;

  AttachmentService(
      AttachmentMapper attachments,
      NoteService notes,
      ObjectStorage storage,
      StorageCleanup cleanup,
      AttachmentProperties properties,
      TransactionTemplate transaction,
      Settings settings) {
    this.attachments = attachments;
    this.notes = notes;
    this.storage = storage;
    this.cleanup = cleanup;
    this.properties = properties;
    this.transaction = transaction;
    this.settings = settings;
  }

  @Transactional(readOnly = true)
  public AttachmentListResponse list(UUID ownerId, UUID noteId) {
    notes.get(ownerId, noteId); // 404 unless it is the user's note
    return new AttachmentListResponse(
        attachments.findByNote(noteId, ownerId).stream().map(AttachmentResponse::from).toList(),
        properties.maxSize().toBytes(),
        settings.number(Setting.ATTACHMENTS_PER_NOTE),
        FileTypes.EXTENSIONS);
  }

  public AttachmentResponse upload(UUID ownerId, UUID noteId, MultipartFile file) {
    notes.get(ownerId, noteId);
    String fileName = cleanFileName(file.getOriginalFilename());
    FileTypes.Kind kind =
        FileTypes.forFileName(fileName)
            .orElseThrow(
                () -> invalid("Allowed types: " + String.join(", ", FileTypes.EXTENSIONS)));
    if (file.isEmpty()) {
      throw invalid("The file is empty.");
    }
    if (file.getSize() > properties.maxSize().toBytes()) {
      throw invalid("The file is larger than " + properties.maxSize().toMegabytes() + " MB.");
    }
    if (!kind.matches().test(head(file))) {
      throw invalid("The file's content does not match its extension.");
    }
    checkRoom(noteId);

    UUID id = UUID.randomUUID();
    String key = noteFolder(ownerId, noteId) + id;
    try (InputStream content = file.getInputStream()) {
      storage.put(key, content, file.getSize(), kind.contentType());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    try {
      Attachment saved =
          transaction.execute(status -> {
            if (attachments.lockNote(noteId, ownerId).isEmpty()) {
              throw new NotFoundException("Note not found."); // deleted meanwhile
            }
            checkRoom(noteId);
            return attachments.insert(
                id, noteId, ownerId, fileName, kind.contentType(), file.getSize(), key);
          });
      return AttachmentResponse.from(Objects.requireNonNull(saved));
    } catch (RuntimeException e) {
      deleteQuietly(key);
      throw e;
    }
  }

  /** The attachment and its content; the caller closes the stream. */
  @Transactional(readOnly = true)
  public Download download(UUID ownerId, UUID noteId, UUID id) {
    Attachment attachment =
        attachments.find(id, noteId, ownerId).orElseThrow(AttachmentService::notFound);
    return new Download(attachment, storage.open(attachment.objectKey()));
  }

  /** An attachment and an open stream of its bytes. */
  public record Download(Attachment attachment, InputStream content) {}

  @Transactional
  public void delete(UUID ownerId, UUID noteId, UUID id) {
    String key = attachments.delete(id, noteId, ownerId).orElseThrow(AttachmentService::notFound);
    cleanup.deleteLater(key);
  }

  /**
   * The note's rows are gone with the cascade; queue the removal of its files in the same
   * transaction, so it happens exactly when the delete commits.
   */
  @EventListener
  void onNoteDeleted(NoteDeletedEvent event) {
    cleanup.deletePrefixLater(noteFolder(event.ownerId(), event.noteId()));
  }

  @EventListener
  void onUserDeleted(UserDeletedEvent event) {
    cleanup.deletePrefixLater(userFolder(event.userId()));
  }

  /** Which of these object keys belong to an attachment (the orphanFiles batch job asks). */
  @Transactional(readOnly = true)
  public Set<String> knownObjectKeys(Collection<String> keys) {
    return keys.isEmpty() ? Set.of() : Set.copyOf(attachments.findExistingObjectKeys(keys));
  }

  private void checkRoom(UUID noteId) {
    int max = settings.number(Setting.ATTACHMENTS_PER_NOTE);
    if (attachments.countByNote(noteId) >= max) {
      throw new ConflictException("A note can have up to " + max + " attachments.");
    }
  }

  /**
   * Keys never contain user input. Everything of one user sits under one prefix, so deleting an
   * account can delete its files in one sweep.
   */
  private static String userFolder(UUID ownerId) {
    return "users/" + ownerId + "/";
  }

  private static String noteFolder(UUID ownerId, UUID noteId) {
    return userFolder(ownerId) + "notes/" + noteId + "/";
  }

  /**
   * The name to show: no folders (some browsers send them), no control characters, at most 255
   * characters. It is only ever displayed and sent back in Content-Disposition.
   */
  static String cleanFileName(@Nullable String original) {
    String name = original == null ? "" : original;
    name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
    name = name.replaceAll("\\p{Cntrl}", "").strip();
    if (name.length() > 255) {
      int dot = name.lastIndexOf('.');
      String extension = dot > 0 && name.length() - dot <= 10 ? name.substring(dot) : "";
      name = name.substring(0, 255 - extension.length()) + extension;
    }
    return name.isEmpty() ? "file" : name;
  }

  private static byte[] head(MultipartFile file) {
    try (InputStream in = file.getInputStream()) {
      return in.readNBytes(FileTypes.HEAD_LENGTH);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private void deleteQuietly(String key) {
    try {
      storage.delete(key);
    } catch (RuntimeException e) {
      log.warn("Could not delete object {}; it is left behind", key, e);
    }
  }

  private static InvalidFieldException invalid(String message) {
    return new InvalidFieldException("file", message);
  }

  private static NotFoundException notFound() {
    return new NotFoundException("Attachment not found.");
  }
}

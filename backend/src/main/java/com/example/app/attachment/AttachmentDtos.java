package com.example.app.attachment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Response bodies of {@link AttachmentController}. */
public final class AttachmentDtos {

  private AttachmentDtos() {}

  /**
   * @param image whether the file can be shown in the page (it is served inline)
   */
  public record AttachmentResponse(
      UUID id, String fileName, String contentType, long size, boolean image, Instant createdAt) {

    static AttachmentResponse from(Attachment attachment) {
      return new AttachmentResponse(
          attachment.id(),
          attachment.fileName(),
          attachment.contentType(),
          attachment.sizeBytes(),
          attachment.contentType().startsWith("image/"),
          attachment.createdAt());
    }
  }

  /**
   * A note's attachments, oldest first, with the limits for adding more.
   *
   * @param maxSize the largest file accepted, in bytes
   * @param maxCount how many files a note may have
   * @param allowedTypes the file extensions accepted, for the file picker and messages
   */
  public record AttachmentListResponse(
      List<AttachmentResponse> items, long maxSize, int maxCount, List<String> allowedTypes) {}
}

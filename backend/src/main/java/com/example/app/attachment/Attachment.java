package com.example.app.attachment;

import java.time.Instant;
import java.util.UUID;

/** A row of the {@code note_attachments} table (see V11__create_note_attachments.sql). */
public record Attachment(
    UUID id,
    UUID noteId,
    UUID ownerId,
    String fileName,
    String contentType,
    long sizeBytes,
    String objectKey,
    Instant createdAt) {}

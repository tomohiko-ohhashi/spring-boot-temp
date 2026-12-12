package com.example.app.note;

import java.time.Instant;
import java.util.UUID;

/** A row of the {@code notes} table (see V2__create_notes.sql). */
public record Note(
    UUID id,
    UUID ownerId,
    String title,
    String body,
    Instant createdAt,
    Instant updatedAt,
    long version,
    int attachmentCount) {}

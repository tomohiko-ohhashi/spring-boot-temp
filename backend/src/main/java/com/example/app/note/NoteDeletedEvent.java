package com.example.app.note;

import java.util.UUID;

/**
 * Published when a note is deleted. Rows that reference it go with the database cascade; files and
 * other data outside the database are cleaned up by listeners after the commit.
 */
public record NoteDeletedEvent(UUID ownerId, UUID noteId) {}

package com.example.app.note;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link NoteController}. */
public final class NoteDtos {

  private NoteDtos() {}

  public record CreateNoteRequest(
      @NotBlank @Size(max = 200) String title, @NotNull @Size(max = 20_000) String body) {}

  /** {@code version} must be the one the client read; a stale version gets 409 Conflict. */
  public record UpdateNoteRequest(
      @NotBlank @Size(max = 200) String title,
      @NotNull @Size(max = 20_000) String body,
      @NotNull Long version) {}

  public record NoteResponse(
      UUID id,
      String title,
      String body,
      Instant createdAt,
      Instant updatedAt,
      long version,
      int attachmentCount) {

    static NoteResponse from(Note note) {
      return new NoteResponse(
          note.id(),
          note.title(),
          note.body(),
          note.createdAt(),
          note.updatedAt(),
          note.version(),
          note.attachmentCount());
    }
  }

  /**
   * Search box text: words in the title or body, or a title with a similar word (a typo).
   *
   * @param q leave out for every note
   */
  public record NoteSearch(@Size(max = 100) @Nullable String q) {}
}

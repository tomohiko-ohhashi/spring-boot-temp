package com.example.app.note;

import com.example.app.common.ConflictException;
import com.example.app.common.Cursor;
import com.example.app.common.CursorPage;
import com.example.app.common.CursorQuery;
import com.example.app.common.LikePatterns;
import com.example.app.common.NotFoundException;
import com.example.app.note.NoteDtos.CreateNoteRequest;
import com.example.app.note.NoteDtos.NoteResponse;
import com.example.app.note.NoteDtos.UpdateNoteRequest;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoteService {

  private final NoteMapper notes;
  private final ApplicationEventPublisher events;

  NoteService(NoteMapper notes, ApplicationEventPublisher events) {
    this.notes = notes;
    this.events = events;
  }

  @Transactional(readOnly = true)
  public CursorPage<NoteResponse> list(UUID ownerId, @Nullable String search, CursorQuery page) {
    Cursor.Position after = Cursor.decode(page.cursor());
    List<Note> rows =
        notes.findPageByOwner(
            ownerId,
            LikePatterns.contains(search),
            LikePatterns.words(search),
            after == null ? null : after.timestamp(),
            after == null ? null : after.id(),
            page.pageSize() + 1);
    return CursorPage.of(rows, page.pageSize(), note -> CursorPage.at(note.updatedAt(), note.id()))
        .map(NoteResponse::from);
  }

  @Transactional(readOnly = true)
  public NoteResponse get(UUID ownerId, UUID id) {
    return NoteResponse.from(find(ownerId, id));
  }

  @Transactional
  public NoteResponse create(UUID ownerId, CreateNoteRequest request) {
    return NoteResponse.from(notes.insert(ownerId, request.title().trim(), request.body()));
  }

  @Transactional
  public NoteResponse update(UUID ownerId, UUID id, UpdateNoteRequest request) {
    return notes
        .update(id, ownerId, request.title().trim(), request.body(), request.version())
        .map(NoteResponse::from)
        .orElseThrow(() -> {
          find(ownerId, id); // 404 if it does not exist (or is not ours)
          return new ConflictException("error.note.changed");
        });
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    if (notes.delete(id, ownerId) == 0) {
      throw notFound();
    }
    events.publishEvent(new NoteDeletedEvent(ownerId, id));
  }

  private Note find(UUID ownerId, UUID id) {
    // "Not found" also for other users' notes, so ids cannot be probed.
    return notes.findByIdAndOwner(id, ownerId).orElseThrow(NoteService::notFound);
  }

  private static NotFoundException notFound() {
    return new NotFoundException("error.notFound.note");
  }
}

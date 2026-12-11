package com.example.app.note;

import com.example.app.common.ConflictException;
import com.example.app.common.NotFoundException;
import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import com.example.app.note.NoteDtos.CreateNoteRequest;
import com.example.app.note.NoteDtos.NoteResponse;
import com.example.app.note.NoteDtos.UpdateNoteRequest;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoteService {

  private final NoteMapper notes;

  NoteService(NoteMapper notes) {
    this.notes = notes;
  }

  @Transactional(readOnly = true)
  public PageResponse<NoteResponse> list(UUID ownerId, PageQuery page) {
    return PageResponse.of(
            notes.findPageByOwner(ownerId, page.pageSize(), page.offset()),
            page,
            notes.countByOwner(ownerId))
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
          return new ConflictException(
              "The note was modified by someone else. Reload and try again.");
        });
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    if (notes.delete(id, ownerId) == 0) {
      throw notFound();
    }
  }

  private Note find(UUID ownerId, UUID id) {
    // "Not found" also for other users' notes, so ids cannot be probed.
    return notes.findByIdAndOwner(id, ownerId).orElseThrow(NoteService::notFound);
  }

  private static NotFoundException notFound() {
    return new NotFoundException("Note not found.");
  }
}

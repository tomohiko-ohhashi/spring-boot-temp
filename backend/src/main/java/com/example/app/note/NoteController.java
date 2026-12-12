package com.example.app.note;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.common.ApiPaths;
import com.example.app.common.CursorPage;
import com.example.app.common.CursorQuery;
import com.example.app.note.NoteDtos.CreateNoteRequest;
import com.example.app.note.NoteDtos.NoteResponse;
import com.example.app.note.NoteDtos.UpdateNoteRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.NOTES)
@Tag(name = "notes")
public class NoteController {

  private final NoteService service;

  NoteController(NoteService service) {
    this.service = service;
  }

  /**
   * The current user's notes, most recently updated first, one cursor page at a time; with {@code
   * q}, only the ones that match (pass the same q with the cursor for the next page).
   */
  @GetMapping
  public CursorPage<NoteResponse> list(
      @AuthenticationPrincipal AppUserPrincipal user,
      @ParameterObject @Valid NoteDtos.NoteSearch search,
      @ParameterObject @Valid CursorQuery page) {
    return service.list(user.id(), search.q(), page);
  }

  @GetMapping("/{id}")
  public NoteResponse get(@AuthenticationPrincipal AppUserPrincipal user, @PathVariable UUID id) {
    return service.get(user.id(), id);
  }

  @PostMapping
  public ResponseEntity<NoteResponse> create(
      @AuthenticationPrincipal AppUserPrincipal user,
      @Valid @RequestBody CreateNoteRequest request) {
    NoteResponse created = service.create(user.id(), request);
    return ResponseEntity.created(URI.create(ApiPaths.NOTES + "/" + created.id())).body(created);
  }

  @PutMapping("/{id}")
  public NoteResponse update(
      @AuthenticationPrincipal AppUserPrincipal user,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateNoteRequest request) {
    return service.update(user.id(), id, request);
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(
      @AuthenticationPrincipal AppUserPrincipal user, @PathVariable UUID id) {
    service.delete(user.id(), id);
    return ResponseEntity.noContent().build();
  }
}

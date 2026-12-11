package com.example.app.attachment;

import com.example.app.attachment.AttachmentDtos.AttachmentListResponse;
import com.example.app.attachment.AttachmentDtos.AttachmentResponse;
import com.example.app.attachment.AttachmentService.Download;
import com.example.app.auth.AppUserPrincipal;
import com.example.app.common.ApiPaths;
import com.example.app.ratelimit.RateLimit;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "attachments")
public class AttachmentController {

  private final AttachmentService service;

  AttachmentController(AttachmentService service) {
    this.service = service;
  }

  /** A note's files, oldest first, with the limits for adding more. */
  @GetMapping(ApiPaths.NOTE_ATTACHMENTS)
  public AttachmentListResponse listAttachments(
      @AuthenticationPrincipal AppUserPrincipal user, @PathVariable UUID noteId) {
    return service.list(user.id(), noteId);
  }

  /**
   * Adds a file (multipart field {@code file}). 400 for a type that is not allowed or content that
   * does not match its extension, 409 when the note is full, 413 when the file is too large.
   */
  @RateLimit("upload")
  @PostMapping(path = ApiPaths.NOTE_ATTACHMENTS, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AttachmentResponse> uploadAttachment(
      @AuthenticationPrincipal AppUserPrincipal user,
      @PathVariable UUID noteId,
      @RequestPart("file") MultipartFile file) {
    AttachmentResponse created = service.upload(user.id(), noteId, file);
    URI location =
        URI.create(
            ApiPaths.NOTE_ATTACHMENT
                .replace("{noteId}", noteId.toString())
                .replace("{id}", created.id().toString()));
    return ResponseEntity.created(location).body(created);
  }

  /**
   * The file itself. Images are shown in the page; everything else downloads with its original
   * name. The content type is the one checked on upload, and the API's CSP (default-src 'none') and
   * nosniff stop a file from running as a page.
   */
  @GetMapping(ApiPaths.NOTE_ATTACHMENT)
  @ApiResponse(
      responseCode = "200",
      content = @Content(mediaType = "*/*", schema = @Schema(type = "string", format = "binary")))
  public ResponseEntity<InputStreamResource> downloadAttachment(
      @AuthenticationPrincipal AppUserPrincipal user,
      @PathVariable UUID noteId,
      @PathVariable UUID id) {
    Download download = service.download(user.id(), noteId, id);
    Attachment attachment = download.attachment();
    ContentDisposition.Builder disposition =
        attachment.contentType().startsWith("image/")
            ? ContentDisposition.inline()
            : ContentDisposition.attachment();
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(attachment.contentType()))
        .contentLength(attachment.sizeBytes())
        .cacheControl(CacheControl.noCache().cachePrivate())
        .header(
            "Content-Disposition",
            disposition.filename(attachment.fileName(), StandardCharsets.UTF_8).build().toString())
        .body(new InputStreamResource(download.content()));
  }

  @DeleteMapping(ApiPaths.NOTE_ATTACHMENT)
  public ResponseEntity<Void> deleteAttachment(
      @AuthenticationPrincipal AppUserPrincipal user,
      @PathVariable UUID noteId,
      @PathVariable UUID id) {
    service.delete(user.id(), noteId, id);
    return ResponseEntity.noContent().build();
  }
}

package com.example.app.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link NotificationController}. */
public final class NotificationDtos {

  private NotificationDtos() {}

  /**
   * @param link a path inside the app to open, such as {@code /account}; null when there is none
   * @param readAt when the user read it; null while unread
   */
  public record NotificationResponse(
      UUID id,
      String title,
      String body,
      @Schema(types = {"string", "null"}) @Nullable String link,
      Instant createdAt,
      @Schema(types = {"string", "null"}) @Nullable Instant readAt) {

    static NotificationResponse from(Notification n) {
      return new NotificationResponse(
          n.id(), n.title(), n.body(), n.link(), n.createdAt(), n.readAt());
    }
  }

  public record UnreadCountResponse(long count) {}

  /**
   * @param link a path inside the app, such as {@code /shop}. Only paths are accepted, so a notice
   *     cannot send users to another site
   */
  public record NoticeRequest(
      @NotBlank @Size(max = 200) String title,
      @NotNull @Size(max = 2000) String body,
      @Nullable
          @Size(max = 500)
          @Pattern(regexp = "^/(?![/\\\\]).*", message = "{validation.localPath}")
          String link) {}

  /**
   * @param recipients how many users got it
   */
  public record NoticeResponse(int recipients) {}
}

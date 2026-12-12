package com.example.app.auth;

import com.example.app.common.Languages;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Request bodies of {@link AccountController}. */
public final class AccountDtos {

  private AccountDtos() {}

  public record UpdateProfileRequest(@NotBlank @Size(max = 100) String displayName) {}

  /**
   * The language of the app and of emails.
   *
   * @param locale a language tag the app supports
   */
  public record UpdateLocaleRequest(
      @Schema(allowableValues = {"en", "ja"}) @NotNull @Pattern(regexp = Languages.PATTERN)
          String locale) {}

  public record ChangePasswordRequest(
      @NotBlank String currentPassword, @NotBlank @Size(min = 12, max = 128) String newPassword) {}

  public record ChangeEmailRequest(
      @NotBlank @Email @Size(max = 254) String newEmail, @NotBlank String currentPassword) {}

  public record ConfirmEmailChangeRequest(@NotBlank @Size(max = 100) String token) {}

  public record DeleteAccountRequest(@NotBlank String currentPassword) {}

  /**
   * One device the user is logged in on.
   *
   * @param id a stable handle for the session (not the session id itself)
   * @param current whether this is the session making the request
   * @param userAgent the browser's User-Agent at login, if it sent one
   * @param ipAddress the client IP at login
   */
  public record SessionResponse(
      String id,
      boolean current,
      Instant createdAt,
      Instant lastActiveAt,
      @Nullable String userAgent,
      @Nullable String ipAddress) {}
}

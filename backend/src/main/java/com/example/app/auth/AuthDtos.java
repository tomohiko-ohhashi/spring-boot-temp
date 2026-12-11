package com.example.app.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link AuthController}. */
public final class AuthDtos {

  private AuthDtos() {}

  /**
   * @param code for accounts with two-factor authentication: a code from the authenticator app or a
   *     backup code. Leave it out first; the answer is 401 {@code mfa-required} when it is needed
   */
  public record LoginRequest(
      @NotBlank @Email String email,
      @NotBlank String password,
      @Nullable @Size(max = 20) String code) {}

  public record RegisterRequest(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(min = 12, max = 128) String password,
      @NotBlank @Size(max = 100) String displayName) {}

  public record VerifyEmailRequest(@NotBlank @Size(max = 100) String token) {}

  public record PasswordResetRequest(@NotBlank @Email @Size(max = 254) String email) {}

  public record PasswordResetConfirmRequest(
      @NotBlank @Size(max = 100) String token,
      @NotBlank @Size(min = 12, max = 128) String newPassword) {}

  public record CsrfResponse(String headerName, String token) {}
}

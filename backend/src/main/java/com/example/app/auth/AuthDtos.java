package com.example.app.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request and response bodies of {@link AuthController}. */
public final class AuthDtos {

  private AuthDtos() {}

  public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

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

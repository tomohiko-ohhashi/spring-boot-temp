package com.example.app.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request bodies of {@link AccountController}. */
public final class AccountDtos {

  private AccountDtos() {}

  public record UpdateProfileRequest(@NotBlank @Size(max = 100) String displayName) {}

  public record ChangePasswordRequest(
      @NotBlank String currentPassword, @NotBlank @Size(min = 12, max = 128) String newPassword) {}

  public record ChangeEmailRequest(
      @NotBlank @Email @Size(max = 254) String newEmail, @NotBlank String currentPassword) {}

  public record ConfirmEmailChangeRequest(@NotBlank @Size(max = 100) String token) {}

  public record DeleteAccountRequest(@NotBlank String currentPassword) {}
}

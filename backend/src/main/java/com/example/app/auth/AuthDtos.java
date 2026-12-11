package com.example.app.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request and response bodies of {@link AuthController}. */
final class AuthDtos {

  private AuthDtos() {}

  record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

  record RegisterRequest(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(min = 12, max = 128) String password,
      @NotBlank @Size(max = 100) String displayName) {}

  record CsrfResponse(String headerName, String token) {}
}

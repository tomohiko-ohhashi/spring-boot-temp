package com.example.app.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;

/** Request and response bodies for passkeys. */
public final class PasskeyDtos {

  private PasskeyDtos() {}

  /**
   * @param credential what {@code navigator.credentials.create()} returned, as JSON ({@code
   *     PublicKeyCredential.toJSON()})
   * @param label a name for the passkey, such as the device it is on
   */
  public record RegisterPasskeyRequest(
      @NotNull @Schema(description = "PublicKeyCredential.toJSON() of the new passkey")
          Map<String, Object> credential,
      @NotBlank @Size(max = 100) String label) {}

  /**
   * @param credential what {@code navigator.credentials.get()} returned, as JSON
   */
  public record PasskeyLoginRequest(
      @NotNull @Schema(description = "PublicKeyCredential.toJSON() of the assertion")
          Map<String, Object> credential) {}

  /**
   * @param id the credential id, Base64URL
   * @param synced whether the passkey is backed up to other devices (iCloud Keychain, Google
   *     Password Manager, ...)
   */
  public record PasskeyResponse(
      String id, String label, Instant createdAt, Instant lastUsedAt, boolean synced) {}
}

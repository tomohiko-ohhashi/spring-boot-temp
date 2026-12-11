package com.example.app.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link MfaController}. */
public final class MfaDtos {

  private MfaDtos() {}

  /**
   * @param enabled whether logging in asks for a code
   * @param enabledAt when it was turned on
   * @param backupCodesLeft unused backup codes; 0 when it is off
   */
  public record MfaStatusResponse(
      boolean enabled, @Nullable Instant enabledAt, int backupCodesLeft) {}

  /** For changes that need the current password. */
  public record PasswordConfirmRequest(@NotBlank String currentPassword) {}

  /**
   * @param secret the secret in Base32, for typing into an app that cannot scan
   * @param otpauthUri what the QR code holds
   */
  public record MfaSetupResponse(String secret, String otpauthUri) {}

  /** A code from the authenticator app, to prove it was set up. */
  public record MfaEnableRequest(@NotBlank @Size(max = 20) String code) {}

  /** Shown once: only hashes are stored. */
  public record BackupCodesResponse(List<String> codes) {}
}

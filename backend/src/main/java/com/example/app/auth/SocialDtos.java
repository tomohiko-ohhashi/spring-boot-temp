package com.example.app.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Response bodies of {@link SocialController}. */
public final class SocialDtos {

  private SocialDtos() {}

  /**
   * A social login that is turned on.
   *
   * @param id open {@code /api/auth/social/start/{id}} to log in with it
   * @param name what to call it on the button
   */
  public record SocialProviderResponse(
      @Schema(allowableValues = {"google", "github", "oidc"}) String id, String name) {}

  /**
   * A social login linked to the account.
   *
   * @param email the address the provider gave last time, to tell accounts apart
   */
  public record SocialLoginResponse(
      @Schema(allowableValues = {"google", "github", "oidc"}) String provider,
      String name,
      @Nullable String email,
      Instant createdAt,
      Instant lastUsedAt) {}

  /**
   * @param url open it in the browser (not with fetch): it goes to the provider and comes back to
   *     the account page with {@code ?social=linked} or {@code ?socialError=...}
   */
  public record SocialLinkResponse(String url) {}
}

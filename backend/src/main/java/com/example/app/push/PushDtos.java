package com.example.app.push;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link PushController}. */
public final class PushDtos {

  private PushDtos() {}

  /**
   * The server's VAPID public key, which the browser needs to subscribe.
   *
   * @param publicKey base64url, or null when Web Push is not set up on this server
   */
  public record PushKeyResponse(@Nullable String publicKey) {}

  /** A browser's push subscription, as {@code PushSubscription.toJSON()} gives it (flattened). */
  public record PushSubscriptionRequest(
      @Schema(description = "URL at the browser's push service") @NotBlank @Size(max = 1000)
          String endpoint,
      @Schema(description = "keys.p256dh: the browser's public key (base64url)")
          @NotBlank
          @Size(max = 100)
          String p256dh,
      @Schema(description = "keys.auth: the browser's authentication secret (base64url)")
          @NotBlank
          @Size(max = 50)
          String auth) {}

  public record PushUnsubscribeRequest(@NotBlank @Size(max = 1000) String endpoint) {}

  /**
   * @param devices how many of the user's browsers the test was sent to
   */
  public record PushTestResponse(int devices) {}
}

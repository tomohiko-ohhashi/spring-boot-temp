package com.example.app.push;

import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Web Push ({@code app.push.*}).
 *
 * @param publicKey the server's VAPID public key: base64url of the 65-byte P-256 point (what {@code
 *     npx web-push generate-vapid-keys} prints) or a PEM block. Browsers bind each subscription to
 *     it, so changing it means every browser has to subscribe again (the app does that on the
 *     user's next visit).
 * @param privateKey the matching private key: base64url of the 32-byte scalar or a PKCS#8 PEM block
 * @param generateKeys without keys, make a pair at startup (local development: every restart then
 *     asks browsers to subscribe again). Off in production, where Web Push is off without keys.
 * @param subject who runs this server, for push services to contact ({@code mailto:} or {@code
 *     https:})
 * @param allowedHosts push services the server sends to (a host or any of its subdomains). The
 *     endpoint comes from the browser, so without this list anyone could make the server send
 *     requests to any address.
 * @param allowHttp accept {@code http://} endpoints (tests with a fake push service only)
 * @param ttl how long a push service keeps a message for a browser that is offline
 * @param timeout connect and read timeout for one request to a push service
 */
@ConfigurationProperties("app.push")
public record PushProperties(
    @Nullable String publicKey,
    @Nullable String privateKey,
    @DefaultValue("true") boolean generateKeys,
    @DefaultValue("mailto:admin@example.com") String subject,
    @DefaultValue({
          "fcm.googleapis.com",
          "updates.push.services.mozilla.com",
          "push.apple.com",
          "notify.windows.com"
        })
        List<String> allowedHosts,
    @DefaultValue("false") boolean allowHttp,
    @DefaultValue("1d") Duration ttl,
    @DefaultValue("10s") Duration timeout) {}

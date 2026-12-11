package com.example.app.push;

import java.net.URI;
import java.net.http.HttpClient;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.util.Locale;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Posts one encrypted message to a browser's push service (RFC 8030) and says how it went. Only
 * endpoints at the allowed push services are contacted, and redirects are not followed.
 */
@Component
class PushSender {

  /** What became of a message. */
  enum Outcome {
    /** The push service took it and will deliver it. */
    ACCEPTED,
    /** The subscription no longer exists (404 or 410): forget the browser. */
    GONE,
    /** Refused for good (a bad request, a key mismatch, too large): retrying will not help. */
    REJECTED
  }

  private final PushProperties properties;
  private final ServerKeys keys;
  private final Clock clock;
  private final JsonMapper json;
  private final RestClient http;

  PushSender(PushProperties properties, ServerKeys keys, Clock clock, JsonMapper json) {
    this.properties = properties;
    this.keys = keys;
    this.clock = clock;
    this.json = json;
    HttpClient client =
        HttpClient.newBuilder()
            .connectTimeout(properties.timeout())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
    factory.setReadTimeout(properties.timeout());
    this.http = RestClient.builder().requestFactory(factory).build();
  }

  /**
   * Checks that an endpoint is at an allowed push service.
   *
   * @throws IllegalArgumentException when it is not
   */
  URI checkEndpoint(String endpoint) {
    URI uri;
    try {
      uri = URI.create(endpoint);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Not a URL", e);
    }
    String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
    boolean secure = scheme.equals("https") && (uri.getPort() == -1 || uri.getPort() == 443);
    if (!secure && !(properties.allowHttp() && scheme.equals("http"))) {
      throw new IllegalArgumentException("Not an https URL");
    }
    if (uri.getRawUserInfo() != null || uri.getHost() == null) {
      throw new IllegalArgumentException("Not a push service URL");
    }
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    boolean allowed =
        properties.allowedHosts().stream()
            .map(allowedHost -> allowedHost.toLowerCase(Locale.ROOT))
            .anyMatch(allowedHost -> host.equals(allowedHost) || host.endsWith("." + allowedHost));
    if (!allowed) {
      throw new IllegalArgumentException("Not a known push service: " + host);
    }
    return uri;
  }

  /**
   * Sends {@code message} to the browser.
   *
   * @throws PushUnavailableException when the push service is busy or down: try again later
   */
  Outcome send(PushSubscription subscription, PushMessage message) {
    ECPublicKey publicKey = keys.publicKey();
    ECPrivateKey privateKey = keys.privateKey();
    if (publicKey == null || privateKey == null) {
      return Outcome.REJECTED; // Web Push is off; nothing to sign with
    }
    URI endpoint = checkEndpoint(subscription.endpoint());
    byte[] body =
        PushEncryption.encrypt(
            json.writeValueAsBytes(message),
            VapidKeys.publicKey(subscription.p256dh()),
            VapidKeys.decode(subscription.auth()));
    String authorization =
        Vapid.authorization(
            endpoint, publicKey, privateKey, properties.subject(), clock.instant(), json);
    HttpStatusCode status;
    try {
      status =
          http.post()
              .uri(endpoint)
              .header("Authorization", authorization)
              .header("TTL", Long.toString(properties.ttl().toSeconds()))
              .header("Urgency", "normal")
              .header("Content-Encoding", "aes128gcm")
              .contentType(MediaType.APPLICATION_OCTET_STREAM)
              .body(body)
              .exchange((request, response) -> response.getStatusCode());
    } catch (ResourceAccessException e) {
      throw new PushUnavailableException("Push service unreachable: " + endpoint.getHost(), e);
    }
    int code = status.value();
    if (status.is2xxSuccessful()) {
      return Outcome.ACCEPTED;
    }
    if (code == 404 || code == 410) {
      return Outcome.GONE;
    }
    if (code == 429 || status.is5xxServerError()) {
      throw new PushUnavailableException(
          "Push service answered " + code + ": " + endpoint.getHost(), null);
    }
    return Outcome.REJECTED;
  }
}

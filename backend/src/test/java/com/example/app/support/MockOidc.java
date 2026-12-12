package com.example.app.support;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * Plays the person at the mock OpenID Connect provider (TestcontainersConfiguration): fills its
 * login form. The same user name is the same person there.
 */
public final class MockOidc {

  private static final HttpClient HTTP = HttpClient.newHttpClient(); // follows no redirects

  private MockOidc() {}

  /**
   * @param authorizeUrl where the app sent the browser (the start address's Location)
   * @return where the provider sends the browser back: the app's callback with code and state
   */
  public static URI logIn(String authorizeUrl, String username, Map<String, Object> claims)
      throws Exception {
    String form =
        "username="
            + URLEncoder.encode(username, StandardCharsets.UTF_8)
            + "&claims="
            + URLEncoder.encode(
                JsonMapper.builder().build().writeValueAsString(claims), StandardCharsets.UTF_8);
    HttpResponse<Void> response =
        HTTP.send(
            HttpRequest.newBuilder(URI.create(authorizeUrl))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(),
            HttpResponse.BodyHandlers.discarding());
    return URI.create(response.headers().firstValue("Location").orElseThrow());
  }
}

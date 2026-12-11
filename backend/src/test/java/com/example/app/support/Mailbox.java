package com.example.app.support;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the emails Mailpit caught, through its HTTP API. */
public final class Mailbox {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final Pattern TOKEN = Pattern.compile("[?&]token=([A-Za-z0-9_-]+)");

  private final RestClient rest;

  public Mailbox(String baseUrl) {
    this.rest = RestClient.builder().baseUrl(baseUrl).build();
  }

  /** The newest email to {@code address}, waiting up to 5 seconds for it to arrive. */
  public Email latestTo(String address) {
    return await()
        .atMost(Duration.ofSeconds(5))
        .pollInterval(Duration.ofMillis(100))
        .until(() -> findLatestTo(address), Optional::isPresent)
        .orElseThrow();
  }

  /** How many emails were sent to {@code address}. */
  public int countTo(String address) {
    return search(address).path("messages_count").asInt();
  }

  private Optional<Email> findLatestTo(String address) {
    JsonNode messages = search(address).path("messages");
    if (messages.isEmpty()) {
      return Optional.empty();
    }
    String id = messages.get(0).path("ID").asString();
    JsonNode message =
        JSON.readTree(rest.get().uri("/api/v1/message/{id}", id).retrieve().body(String.class));
    return Optional.of(
        new Email(
            message.path("Subject").asString(),
            message.path("Text").asString(),
            message.path("HTML").asString()));
  }

  private JsonNode search(String address) {
    return JSON.readTree(
        rest.get()
            .uri(uri ->
                uri.path("/api/v1/search").queryParam("query", "to:\"" + address + "\"").build())
            .retrieve()
            .body(String.class));
  }

  /** A received email: its plain-text part and its HTML part. */
  public record Email(String subject, String text, String html) {

    /** The {@code token} query parameter of the link in the email. */
    public String token() {
      Matcher matcher = TOKEN.matcher(text);
      if (!matcher.find()) {
        throw new AssertionError("No link with a token in: " + text);
      }
      return matcher.group(1);
    }
  }
}

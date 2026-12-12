package com.example.app.integration.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.app.common.ApiPaths;
import com.example.app.support.IntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

/** Sends webhooks the way the inventory system would: signed, over plain HTTP, no session. */
@IntegrationTest
class WebhookIntegrationTest {

  private static final Duration WAIT = Duration.ofSeconds(15);
  private static final HttpClient HTTP = HttpClient.newHttpClient();

  @Value("${local.server.port}")
  int port;

  @Value("${app.webhooks.inventory-secret}")
  String secret;

  @Autowired JdbcTemplate jdbc;

  private String sku;

  @BeforeEach
  void addProduct() {
    sku = "HOOK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    jdbc.update(
        "INSERT INTO products (sku, name, price, updated_at) VALUES (?, 'Hook test', 1000,"
            + " now() - interval '1 day')",
        sku);
  }

  @Test
  void aSignedPriceChangeIsApplied() throws Exception {
    HttpResponse<String> response = send(newId(), priceChange(1500, Instant.now()));

    assertThat(response.statusCode()).isEqualTo(204);
    assertThat(response.headers().allValues("Set-Cookie"))
        .noneMatch(cookie -> cookie.startsWith("SESSION=")); // no session for a machine caller
    await().atMost(WAIT).until(() -> price() == 1500);
  }

  @Test
  void aRepeatIsAcceptedButNotAppliedAgain() throws Exception {
    String id = newId();
    send(id, priceChange(1500, Instant.now()));
    await().atMost(WAIT).until(() -> price() == 1500);
    jdbc.update(
        "UPDATE products SET price = 900, updated_at = now() - interval '1 day' WHERE sku = ?",
        sku);

    assertThat(send(id, priceChange(1500, Instant.now())).statusCode()).isEqualTo(204);

    assertThat(tasksFor(id)).isZero(); // nothing queued for the repeat
    assertThat(price()).isEqualTo(900);
  }

  @Test
  void anOlderChangeArrivingLateDoesNotUndoANewerOne() throws Exception {
    Instant now = Instant.now();
    send(newId(), priceChange(1500, now));
    await().atMost(WAIT).until(() -> price() == 1500);

    String late = newId();
    send(late, priceChange(1200, now.minusSeconds(60)));
    await().atMost(WAIT).until(() -> tasksFor(late) == 0);
    assertThat(price()).isEqualTo(1500);
  }

  @Test
  void aDiscontinuedProductIsTakenOffSale() throws Exception {
    String body =
        """
        {"type":"product.discontinued","timestamp":"%s","data":{"sku":"%s"}}\
        """
            .formatted(Instant.now(), sku);
    assertThat(send(newId(), body).statusCode()).isEqualTo(204);
    await()
        .atMost(WAIT)
        .until(() ->
            Boolean.FALSE.equals(
                jdbc.queryForObject(
                    "SELECT active FROM products WHERE sku = ?", Boolean.class, sku)));
  }

  @Test
  void aWrongSignatureIsRefused() throws Exception {
    String id = newId();
    String body = priceChange(1500, Instant.now());
    long now = Instant.now().getEpochSecond();
    String forged = new WebhookSignature("someone-elses-secret-value").sign(id, now, bytes(body));

    HttpResponse<String> response = post(id, Long.toString(now), forged, body);

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(response.body()).contains("urn:problem-type:invalid-signature");
    assertThat(events(id)).isZero();
  }

  @Test
  void aReplayedOldMessageIsRefused() throws Exception {
    String id = newId();
    String body = priceChange(1500, Instant.now());
    long old = Instant.now().minus(Duration.ofMinutes(10)).getEpochSecond();
    String signature = new WebhookSignature(secret).sign(id, old, bytes(body));

    assertThat(post(id, Long.toString(old), signature, body).statusCode()).isEqualTo(401);
  }

  @Test
  void aMessageThatIsNotAnEventIsABadRequest() throws Exception {
    assertThat(send(newId(), "not json").statusCode()).isEqualTo(400);
    assertThat(send(newId(), "{\"type\":\"product.price-changed\"}").statusCode()).isEqualTo(400);
    HttpResponse<String> noHeaders =
        HTTP.send(
            HttpRequest.newBuilder(url())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(noHeaders.statusCode()).isEqualTo(400);
  }

  private String priceChange(int price, Instant at) {
    return """
    {"type":"product.price-changed","timestamp":"%s","data":{"sku":"%s","price":%d}}\
    """
        .formatted(at, sku, price);
  }

  private HttpResponse<String> send(String id, String body) throws Exception {
    long now = Instant.now().getEpochSecond();
    return post(
        id, Long.toString(now), new WebhookSignature(secret).sign(id, now, bytes(body)), body);
  }

  private HttpResponse<String> post(String id, String timestamp, String signature, String body)
      throws Exception {
    return HTTP.send(
        HttpRequest.newBuilder(url())
            .header("Content-Type", "application/json")
            .header("webhook-id", id)
            .header("webhook-timestamp", timestamp)
            .header("webhook-signature", signature)
            .POST(HttpRequest.BodyPublishers.ofByteArray(bytes(body)))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private URI url() {
    return URI.create("http://localhost:" + port + ApiPaths.WEBHOOK_INVENTORY);
  }

  private static byte[] bytes(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }

  private static String newId() {
    return "msg_" + UUID.randomUUID();
  }

  private int price() {
    Integer price =
        jdbc.queryForObject("SELECT price FROM products WHERE sku = ?", Integer.class, sku);
    return price == null ? -1 : price;
  }

  private long tasksFor(String id) {
    Long count =
        jdbc.queryForObject(
            "SELECT count(*) FROM task_queue WHERE payload ->> 'eventId' = ?", Long.class, id);
    return count == null ? 0 : count;
  }

  private long events(String id) {
    Map<String, Object> row =
        jdbc.queryForMap("SELECT count(*) AS n FROM webhook_events WHERE event_id = ?", id);
    return ((Number) row.get("n")).longValue();
  }
}

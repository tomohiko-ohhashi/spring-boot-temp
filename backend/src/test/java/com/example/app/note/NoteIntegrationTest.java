package com.example.app.note;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

@IntegrationTest
class NoteIntegrationTest {

  @Value("${local.server.port}")
  int port;

  ApiClient alice;
  ApiClient bob;

  @BeforeEach
  void setUp() {
    alice = registeredUser();
    bob = registeredUser();
  }

  @Test
  void createReadUpdateDelete() {
    var created = alice.post("/api/notes", Map.of("title", "  First  ", "body", "hello"));
    assertThat(created.status()).isEqualTo(201);
    String id = created.json().get("id").asString();
    assertThat(created.headers().getLocation()).hasPath("/api/notes/" + id);
    assertThat(created.json().get("title").asString()).isEqualTo("First");
    assertThat(created.json().get("version").asLong()).isZero();

    var list = alice.get("/api/notes");
    assertThat(list.json().get("content").size()).isEqualTo(1);
    assertThat(list.json().get("totalElements").asInt()).isEqualTo(1);

    var updated =
        alice.put("/api/notes/" + id, Map.of("title", "Renamed", "body", "edited", "version", 0));
    assertThat(updated.status()).isEqualTo(200);
    assertThat(updated.json().get("version").asLong()).isEqualTo(1);

    assertThat(alice.delete("/api/notes/" + id).status()).isEqualTo(204);
    assertThat(alice.get("/api/notes/" + id).status()).isEqualTo(404);
  }

  @Test
  void staleVersionIsAConflict() {
    String id =
        alice.post("/api/notes", Map.of("title", "t", "body", "")).json().get("id").asString();
    alice.put("/api/notes/" + id, Map.of("title", "v1", "body", "", "version", 0));

    var stale = alice.put("/api/notes/" + id, Map.of("title", "v2", "body", "", "version", 0));
    assertThat(stale.status()).isEqualTo(409);
  }

  @Test
  void pageSizeIsLimited() {
    assertThat(alice.get("/api/notes?size=1000").status()).isEqualTo(400);
  }

  @Test
  void usersCannotSeeEachOthersNotes() {
    String id =
        alice
            .post("/api/notes", Map.of("title", "private", "body", ""))
            .json()
            .get("id")
            .asString();

    assertThat(bob.get("/api/notes/" + id).status()).isEqualTo(404);
    assertThat(bob.put("/api/notes/" + id, Map.of("title", "x", "body", "", "version", 0)).status())
        .isEqualTo(404);
    assertThat(bob.delete("/api/notes/" + id).status()).isEqualTo(404);
    assertThat(bob.get("/api/notes").json().get("content").size()).isZero();
  }

  @Test
  void invalidInputIsRejectedWithFieldErrors() {
    var response = alice.post("/api/notes", Map.of("title", "", "body", "x"));
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.headers().getContentType()).hasToString("application/problem+json");
    assertThat(response.json().get("errors").has("title")).isTrue();
  }

  private ApiClient registeredUser() {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            "/api/auth/register",
            Map.of(
                "email", "u-" + UUID.randomUUID() + "@example.com",
                "password", "correct-horse-battery",
                "displayName", "Test"));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }
}

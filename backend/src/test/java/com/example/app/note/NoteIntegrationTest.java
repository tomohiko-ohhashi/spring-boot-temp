package com.example.app.note;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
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
    assertThat(list.json().get("items").size()).isEqualTo(1);
    assertThat(list.json().get("nextCursor").isNull()).isTrue();

    var updated =
        alice.put("/api/notes/" + id, Map.of("title", "Renamed", "body", "edited", "version", 0));
    assertThat(updated.status()).isEqualTo(200);
    assertThat(updated.json().get("version").asLong()).isEqualTo(1);

    assertThat(alice.delete("/api/notes/" + id).status()).isEqualTo(204);
    assertThat(alice.get("/api/notes/" + id).status()).isEqualTo(404);
  }

  @Test
  void searchOnlyLooksAtYourOwnNotes() {
    alice.post("/api/notes", Map.of("title", "Trip to Kyoto", "body", "book the hotel"));
    alice.post("/api/notes", Map.of("title", "Groceries", "body", "milk"));
    bob.post("/api/notes", Map.of("title", "Hotel ideas", "body", ""));

    var found = alice.get("/api/notes?q=hotel");
    assertThat(found.status()).isEqualTo(200);
    assertThat(found.json().get("items").size()).isEqualTo(1);
    assertThat(found.json().get("items").get(0).get("title").asString()).isEqualTo("Trip to Kyoto");

    assertThat(alice.get("/api/notes?q=" + "x".repeat(101)).status()).isEqualTo(400);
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
  void theCursorWalksThroughEveryNoteOnce() {
    for (int i = 1; i <= 5; i++) {
      alice.post("/api/notes", Map.of("title", "n" + i, "body", ""));
    }
    List<String> titles = new ArrayList<>();
    String cursor = null;
    do {
      var page = alice.get("/api/notes?size=2" + (cursor == null ? "" : "&cursor=" + cursor));
      assertThat(page.status()).isEqualTo(200);
      page.json().get("items").forEach(note -> titles.add(note.get("title").asString()));
      cursor =
          page.json().get("nextCursor").isNull() ? null : page.json().get("nextCursor").asString();
    } while (cursor != null);
    assertThat(titles).containsExactly("n5", "n4", "n3", "n2", "n1");
  }

  @Test
  void aBrokenCursorIsABadRequest() {
    var response = alice.get("/api/notes?cursor=not-a-cursor");
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().get("type").asString()).isEqualTo("urn:problem-type:invalid-cursor");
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
    assertThat(bob.get("/api/notes").json().get("items").size()).isZero();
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
                "email",
                "u-" + UUID.randomUUID() + "@example.com",
                "password",
                "correct-horse-battery",
                "displayName",
                "Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }
}

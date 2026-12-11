package com.example.app.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.example.app.common.ApiPaths;
import com.example.app.storage.ObjectStorage;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class AttachmentIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  /** The smallest valid PNG: one transparent pixel. */
  static final byte[] PNG =
      Base64.getDecoder()
          .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

  @Value("${local.server.port}")
  int port;

  @Autowired ObjectStorage storage;

  @Test
  void uploadListDownloadAndDelete() {
    ApiClient client = register();
    String note = createNote(client);

    var image = client.upload(attachments(note), "dot.png", PNG);
    assertThat(image.status()).isEqualTo(201);
    JsonNode imageJson = image.json();
    assertThat(imageJson.get("contentType").asString()).isEqualTo("image/png");
    assertThat(imageJson.get("image").asBoolean()).isTrue();
    String imageId = imageJson.get("id").asString();
    assertThat(image.headers().getLocation()).hasToString(attachment(note, imageId));

    byte[] text = "こんにちは\n".getBytes(StandardCharsets.UTF_8);
    String textId =
        client.upload(attachments(note), "C:\\Users\\me\\メモ.txt", text).json().get("id").asString();

    JsonNode list = client.get(attachments(note)).json();
    assertThat(list.get("items")).hasSize(2);
    assertThat(list.get("items").get(1).get("fileName").asString()).isEqualTo("メモ.txt");
    assertThat(list.get("maxSize").asLong()).isEqualTo(10L * 1024 * 1024);
    assertThat(list.get("maxCount").asInt()).isEqualTo(10);
    assertThat(client.get(ApiPaths.NOTES + "/" + note).json().get("attachmentCount").asInt())
        .isEqualTo(2);

    var shown = client.download(attachment(note, imageId));
    assertThat(shown.status()).isEqualTo(200);
    assertThat(shown.body()).isEqualTo(PNG);
    assertThat(shown.headers().getContentType()).hasToString("image/png");
    assertThat(shown.headers().getContentDisposition().isInline()).isTrue();
    assertThat(shown.headers().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");

    var saved = client.download(attachment(note, textId));
    assertThat(saved.body()).isEqualTo(text);
    assertThat(saved.headers().getContentType()).hasToString("text/plain");
    assertThat(saved.headers().getContentDisposition().isAttachment()).isTrue();
    assertThat(saved.headers().getContentDisposition().getFilename()).isEqualTo("メモ.txt");

    assertThat(client.delete(attachment(note, imageId)).status()).isEqualTo(204);
    assertThat(client.get(attachments(note)).json().get("items")).hasSize(1);
    assertThat(client.download(attachment(note, imageId)).status()).isEqualTo(404);
    String userId = client.get(ApiPaths.AUTH_ME).json().get("id").asString();
    assertGone(key(userId, note, imageId));
  }

  @Test
  void onlyAllowedTypesWhoseContentMatches() {
    ApiClient client = register();
    String note = createNote(client);
    byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

    for (var upload :
        Map.of(
                "page.html", html,
                "cat.png", html,
                "logo.svg", html,
                "binary.txt", new byte[] {'a', 0, 'b'},
                "empty.txt", new byte[0])
            .entrySet()) {
      var response = client.upload(attachments(note), upload.getKey(), upload.getValue());
      assertThat(response.status()).as(upload.getKey()).isEqualTo(400);
      assertThat(response.json().get("errors").has("file")).as(upload.getKey()).isTrue();
    }
    assertThat(client.get(attachments(note)).json().get("items")).isEmpty();
  }

  @Test
  void aTooLargeFileIsRefused() {
    ApiClient client = register();
    String note = createNote(client);
    byte[] big = new byte[10 * 1024 * 1024 + 1];
    Arrays.fill(big, (byte) 'a');
    var response = client.upload(attachments(note), "big.txt", big);
    assertThat(response.status()).isEqualTo(413);
    assertThat(response.json().get("type").asString())
        .isEqualTo("urn:problem-type:content-too-large");
  }

  @Test
  void aNoteHoldsAtMostTenFiles() {
    ApiClient client = register();
    String note = createNote(client);
    for (int i = 0; i < 10; i++) {
      assertThat(client.upload(attachments(note), i + ".png", PNG).status()).isEqualTo(201);
    }
    assertThat(client.upload(attachments(note), "11.png", PNG).status()).isEqualTo(409);
  }

  @Test
  void someoneElsesNoteAndFilesAreNotFound() {
    ApiClient owner = register();
    String note = createNote(owner);
    String id = owner.upload(attachments(note), "dot.png", PNG).json().get("id").asString();

    ApiClient other = register();
    assertThat(other.get(attachments(note)).status()).isEqualTo(404);
    assertThat(other.upload(attachments(note), "x.png", PNG).status()).isEqualTo(404);
    assertThat(other.download(attachment(note, id)).status()).isEqualTo(404);
    assertThat(other.delete(attachment(note, id)).status()).isEqualTo(404);
    assertThat(owner.download(attachment(note, id)).status()).isEqualTo(200);
  }

  @Test
  void deletingTheNoteOrTheAccountDeletesTheFiles() throws IOException {
    ApiClient client = register();
    String userId = client.get(ApiPaths.AUTH_ME).json().get("id").asString();
    String first = createNote(client);
    String second = createNote(client);
    String firstFile = client.upload(attachments(first), "a.png", PNG).json().get("id").asString();
    String secondFile =
        client.upload(attachments(second), "b.png", PNG).json().get("id").asString();

    assertThat(client.delete(ApiPaths.NOTES + "/" + first).status()).isEqualTo(204);
    assertGone(key(userId, first, firstFile));
    assertStored(key(userId, second, secondFile));

    var deleted = client.post(ApiPaths.ACCOUNT_DELETE, Map.of("currentPassword", PASSWORD));
    assertThat(deleted.status()).isEqualTo(204);
    assertGone(key(userId, second, secondFile));
  }

  @Test
  void uploadsNeedTheCsrfToken() {
    ApiClient client = register();
    String note = createNote(client);
    var response = client.postWithoutCsrf(attachments(note), Map.of());
    assertThat(response.status()).isEqualTo(403);
  }

  private void assertStored(String key) throws IOException {
    try (InputStream in = storage.open(key)) {
      assertThat(in.readAllBytes()).isEqualTo(PNG);
    }
  }

  /** Files are deleted by the task queue right after the commit, so allow it a moment. */
  private void assertGone(String key) {
    await()
        .atMost(Duration.ofSeconds(15))
        .untilAsserted(() ->
            assertThatThrownBy(
                    () -> {
                      try (InputStream in = storage.open(key)) {
                        in.transferTo(OutputStream.nullOutputStream());
                      }
                    })
                .isInstanceOf(NoSuchKeyException.class));
  }

  private static String key(String userId, String noteId, String attachmentId) {
    return "users/" + userId + "/notes/" + noteId + "/" + attachmentId;
  }

  private ApiClient register() {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                "files-" + UUID.randomUUID() + "@example.com",
                "password",
                PASSWORD,
                "displayName",
                "File Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String createNote(ApiClient client) {
    return client
        .post(ApiPaths.NOTES, Map.of("title", "With files", "body", ""))
        .json()
        .get("id")
        .asString();
  }

  private static String attachments(String noteId) {
    return ApiPaths.NOTE_ATTACHMENTS.replace("{noteId}", noteId);
  }

  private static String attachment(String noteId, String id) {
    return ApiPaths.NOTE_ATTACHMENT.replace("{noteId}", noteId).replace("{id}", id);
  }
}

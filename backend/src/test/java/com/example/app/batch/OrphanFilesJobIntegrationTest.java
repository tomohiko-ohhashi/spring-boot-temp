package com.example.app.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.app.common.ApiPaths;
import com.example.app.storage.ObjectStorage;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.TestPropertySource;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/** Every file counts as old enough here; in production only those older than a day do. */
@IntegrationTest
@TestPropertySource(properties = "app.batch.orphan-files.min-age=0s")
class OrphanFilesJobIntegrationTest {

  private static final byte[] PNG =
      Base64.getDecoder()
          .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

  @Value("${local.server.port}")
  int port;

  @Autowired ObjectStorage storage;
  @Autowired JobOperator jobOperator;
  @Autowired Job orphanFiles;

  @Test
  void deletesFilesNoAttachmentPointsTo() throws Exception {
    ApiClient client = new ApiClient(port);
    client.post(
        ApiPaths.AUTH_REGISTER,
        Map.of(
            "email",
            "orphans-" + UUID.randomUUID() + "@example.com",
            "password",
            "correct-horse-battery",
            "displayName",
            "Orphans",
            "acceptTerms",
            true));
    String userId = client.get(ApiPaths.AUTH_ME).json().get("id").asString();
    String note =
        client.post(ApiPaths.NOTES, Map.of("title", "t", "body", "")).json().get("id").asString();
    String attachmentId =
        client
            .upload(ApiPaths.NOTE_ATTACHMENTS.replace("{noteId}", note), "dot.png", PNG)
            .json()
            .get("id")
            .asString();
    String attached = "users/" + userId + "/notes/" + note + "/" + attachmentId;
    String orphan = "users/" + userId + "/notes/" + note + "/" + UUID.randomUUID();
    String elsewhere = "exports/" + UUID.randomUUID(); // outside users/: never touched
    put(orphan);
    put(elsewhere);

    JobExecution run = jobOperator.startNextInstance(orphanFiles);

    assertThat(run.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThatThrownBy(() -> read(orphan)).isInstanceOf(NoSuchKeyException.class);
    assertThat(read(attached)).isEqualTo(PNG);
    assertThat(read(elsewhere)).isEqualTo(PNG);
  }

  private void put(String key) {
    storage.put(key, new ByteArrayInputStream(PNG), PNG.length, "image/png");
  }

  private byte[] read(String key) throws IOException {
    try (InputStream in = storage.open(key)) {
      return in.readAllBytes();
    }
  }
}

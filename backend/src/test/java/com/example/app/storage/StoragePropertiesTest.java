package com.example.app.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class StoragePropertiesTest {

  /** application-prod.yaml sets {@code endpoint: ${STORAGE_ENDPOINT:}}: empty means Amazon S3. */
  @Test
  void emptyEndpointAndKeysMeanAmazonS3() {
    StorageProperties properties =
        bind(
            Map.of(
                "app.storage.bucket", "files",
                "app.storage.region", "ap-northeast-1",
                "app.storage.endpoint", "",
                "app.storage.access-key", "",
                "app.storage.secret-key", ""));

    assertThat(properties.endpoint()).isNull();
    assertThat(properties.createBucket()).isFalse();
  }

  @Test
  void anEndpointIsKept() {
    StorageProperties properties =
        bind(
            Map.of(
                "app.storage.bucket",
                "files",
                "app.storage.endpoint",
                "https://storage.googleapis.com"));

    assertThat(properties.endpoint()).hasToString("https://storage.googleapis.com");
    assertThat(properties.region()).isEqualTo("us-east-1");
  }

  private static StorageProperties bind(Map<String, String> values) {
    return new Binder(new MapConfigurationPropertySource(values))
        .bind("app.storage", StorageProperties.class)
        .get();
  }
}

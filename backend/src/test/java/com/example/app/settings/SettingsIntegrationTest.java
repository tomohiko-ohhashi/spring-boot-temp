package com.example.app.settings;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class SettingsIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Autowired JdbcTemplate jdbc;
  @Autowired Settings settings;

  @AfterEach
  void backToDefaults() {
    jdbc.update("DELETE FROM app_settings");
    settings.refresh();
  }

  @Test
  void everySettingIsListedWithItsDefault() {
    JsonNode list = admin().get(ApiPaths.ADMIN_SETTINGS).json();
    assertThat(list).extracting(s -> s.get("key").asString()).contains("sign-up.open");
    JsonNode signUp = null;
    for (JsonNode setting : list) {
      if (setting.get("key").asString().equals("sign-up.open")) {
        signUp = setting;
      }
    }
    assertThat(signUp).isNotNull();
    assertThat(signUp.get("type").asString()).isEqualTo("BOOLEAN");
    assertThat(signUp.get("value").asString()).isEqualTo("true");
    assertThat(signUp.get("version").isNull()).isTrue();
  }

  @Test
  void closingSignUpStopsNewAccountsAndIsAudited() {
    ApiClient admin = admin();
    JsonNode changed = change(admin, "sign-up.open", "false", null).json();
    assertThat(changed.get("value").asString()).isEqualTo("false");
    assertThat(changed.get("version").asLong()).isZero();
    assertThat(changed.get("updatedBy").asString()).isEqualTo("admin@example.com");

    assertThat(
            new ApiClient(port).get(ApiPaths.SETTINGS_PUBLIC).json().get("signUpOpen").asBoolean())
        .isFalse();
    ApiClient.Response refused = register(new ApiClient(port));
    assertThat(refused.status()).isEqualTo(403);
    assertThat(refused.json().get("detail").asString()).isEqualTo("Sign-up is closed for now.");

    JsonNode event =
        admin
            .get(ApiPaths.ADMIN_AUDIT_EVENTS + "?action=SETTING_CHANGED&size=1")
            .json()
            .get("items")
            .get(0);
    assertThat(event.get("targetId").asString()).isEqualTo("sign-up.open");
    assertThat(event.get("details").get("from").asString()).isEqualTo("true");
    assertThat(event.get("details").get("to").asString()).isEqualTo("false");

    assertThat(admin.delete(setting("sign-up.open") + "?version=0").status()).isEqualTo(200);
    assertThat(register(new ApiClient(port)).status()).isEqualTo(201);
  }

  @Test
  void theAnnouncementIsPublic() {
    change(admin(), "announcement", "  Maintenance on Sunday 02:00-03:00  ", null);
    JsonNode body = new ApiClient(port).get(ApiPaths.SETTINGS_PUBLIC).json();
    assertThat(body.get("announcement").asString()).isEqualTo("Maintenance on Sunday 02:00-03:00");
  }

  @Test
  void theAttachmentLimitComesFromTheSetting() {
    change(admin(), "notes.attachments-per-note", "1", null);
    ApiClient user = new ApiClient(port);
    assertThat(register(user).status()).isEqualTo(201);
    String note =
        user.post(ApiPaths.NOTES, Map.of("title", "Files", "body", "")).json().get("id").asString();
    String path = ApiPaths.NOTE_ATTACHMENTS.replace("{noteId}", note);
    byte[] text = "hello".getBytes(StandardCharsets.UTF_8);

    assertThat(user.upload(path, "a.txt", text).status()).isEqualTo(201);
    ApiClient.Response second = user.upload(path, "b.txt", text);
    assertThat(second.status()).isEqualTo(409);
    assertThat(second.json().get("detail").asString()).contains("up to 1 attachments");
  }

  @Test
  void valuesMustFitTheirType() {
    ApiClient admin = admin();
    ApiClient.Response notBoolean = change(admin, "sign-up.open", "maybe", null);
    assertThat(notBoolean.status()).isEqualTo(400);
    assertThat(notBoolean.json().get("errors").get("value").asString())
        .isEqualTo("Must be true or false.");
    assertThat(change(admin, "notes.attachments-per-note", "1001", null).status()).isEqualTo(400);
    assertThat(change(admin, "announcement", "two\nlines", null).status()).isEqualTo(400);
    assertThat(change(admin, "no-such-setting", "1", null).status()).isEqualTo(404);
  }

  @Test
  void aStaleVersionIsRefused() {
    ApiClient admin = admin();
    assertThat(change(admin, "announcement", "first", null).status()).isEqualTo(200);
    // Someone else saved first: the screen still showed the default.
    assertThat(change(admin, "announcement", "second", null).status()).isEqualTo(409);
    assertThat(change(admin, "announcement", "second", 0L).status()).isEqualTo(200);
    assertThat(change(admin, "announcement", "third", 0L).status()).isEqualTo(409);
    assertThat(admin.delete(setting("announcement") + "?version=0").status()).isEqualTo(409);
  }

  @Test
  void aStoredValueThatNoLongerFitsFallsBackToTheDefault() {
    jdbc.update("INSERT INTO app_settings (key, value) VALUES ('notes.attachments-per-note', 'x')");
    settings.refresh();
    assertThat(settings.number(Setting.ATTACHMENTS_PER_NOTE)).isEqualTo(10);
  }

  @Test
  void onlyThoseWithSettingsWriteMayChangeThem() {
    ApiClient support = login("support@example.com", "support-password");
    assertThat(support.get(ApiPaths.ADMIN_SETTINGS).status()).isEqualTo(403);
    assertThat(change(support, "sign-up.open", "false", null).status()).isEqualTo(403);
  }

  private static ApiClient.Response change(
      ApiClient client, String key, String value, @Nullable Long version) {
    Map<String, Object> body = new HashMap<>();
    body.put("value", value);
    body.put("version", version);
    return client.put(setting(key), body);
  }

  private static String setting(String key) {
    return ApiPaths.ADMIN_SETTING.replace("{key}", key);
  }

  private ApiClient admin() {
    return login("admin@example.com", "admin-password");
  }

  private ApiClient login(String email, String password) {
    ApiClient client = new ApiClient(port);
    assertThat(client.login(email, password).status()).isEqualTo(200);
    return client;
  }

  private static ApiClient.Response register(ApiClient client) {
    return client.post(
        ApiPaths.AUTH_REGISTER,
        Map.of(
            "email",
            "settings-" + UUID.randomUUID() + "@example.com",
            "password",
            "correct-horse-battery",
            "displayName",
            "Settings Test",
            "acceptTerms",
            true));
  }
}

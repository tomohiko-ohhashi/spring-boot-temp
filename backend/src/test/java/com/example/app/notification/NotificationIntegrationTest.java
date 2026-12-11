package com.example.app.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class NotificationIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Autowired NotificationService notifications;
  @Autowired JdbcTemplate jdbc;

  @Test
  void aNewUserIsWelcomed() {
    ApiClient client = register();
    assertThat(unread(client)).isEqualTo(1);
    JsonNode first = client.get(ApiPaths.NOTIFICATIONS).json().get("items").get(0);
    assertThat(first.get("title").asString()).isEqualTo("Welcome, Bell Test");
    assertThat(first.get("link").asString()).isEqualTo("/notes");
    assertThat(first.get("readAt").isNull()).isTrue();
  }

  @Test
  void securityChangesLeaveANotice() {
    ApiClient client = register();
    client.put(
        ApiPaths.ACCOUNT_PASSWORD,
        Map.of("currentPassword", PASSWORD, "newPassword", "a-brand-new-password"));
    JsonNode newest = client.get(ApiPaths.NOTIFICATIONS).json().get("items").get(0);
    assertThat(newest.get("title").asString()).isEqualTo("Your password was changed");
    assertThat(newest.get("link").asString()).isEqualTo("/account");
    assertThat(unread(client)).isEqualTo(2);
  }

  /** The daily cleanup drops read notifications past the retention; ShedLock records the run. */
  @Test
  void oldReadNotificationsAreDeleted() {
    ApiClient client = register();
    client.put(
        ApiPaths.ACCOUNT_PASSWORD,
        Map.of("currentPassword", PASSWORD, "newPassword", "a-brand-new-password"));
    JsonNode items = client.get(ApiPaths.NOTIFICATIONS).json().get("items");
    String oldRead = items.get(1).get("id").asString(); // the welcome
    client.post(read(oldRead), Map.of());
    jdbc.update(
        "UPDATE notifications SET read_at = now() - interval '91 days' WHERE id = ?::uuid",
        oldRead);

    notifications.deleteOldReadNotifications();

    JsonNode left = client.get(ApiPaths.NOTIFICATIONS).json().get("items");
    assertThat(left).hasSize(1); // the unread password notice stays
    assertThat(left.get(0).get("title").asString()).isEqualTo("Your password was changed");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM shedlock WHERE name = 'notification-cleanup'", Long.class))
        .isEqualTo(1);
  }

  @Test
  void readingOneOrAllClearsTheBadge() {
    ApiClient client = register();
    client.put(
        ApiPaths.ACCOUNT_PASSWORD,
        Map.of("currentPassword", PASSWORD, "newPassword", "a-brand-new-password"));
    String id = client.get(ApiPaths.NOTIFICATIONS).json().get("items").get(0).get("id").asString();

    assertThat(client.post(read(id), Map.of()).status()).isEqualTo(204);
    assertThat(unread(client)).isEqualTo(1);
    assertThat(client.post(ApiPaths.NOTIFICATIONS_READ_ALL, Map.of()).status()).isEqualTo(204);
    assertThat(unread(client)).isZero();
    for (JsonNode item : client.get(ApiPaths.NOTIFICATIONS).json().get("items")) {
      assertThat(item.get("readAt").isNull()).isFalse();
    }
  }

  @Test
  void someoneElsesNotificationIsNotFound() {
    ApiClient owner = register();
    String id = owner.get(ApiPaths.NOTIFICATIONS).json().get("items").get(0).get("id").asString();
    ApiClient other = register();
    assertThat(other.post(read(id), Map.of()).status()).isEqualTo(404);
    assertThat(unread(owner)).isEqualTo(1);
  }

  @Test
  void thePagesFollowTheCursor() {
    ApiClient client = register();
    for (int i = 0; i < 3; i++) {
      client.put(
          ApiPaths.ACCOUNT_PROFILE, Map.of("displayName", "Name " + i)); // no notice: not security
      client.put(
          ApiPaths.ACCOUNT_PASSWORD,
          Map.of(
              "currentPassword",
              i == 0 ? PASSWORD : "new-password-" + (i - 1),
              "newPassword",
              "new-password-" + i));
    }
    JsonNode first = client.get(ApiPaths.NOTIFICATIONS + "?size=2").json();
    assertThat(first.get("items")).hasSize(2);
    String cursor = first.get("nextCursor").asString();
    JsonNode second = client.get(ApiPaths.NOTIFICATIONS + "?size=2&cursor=" + cursor).json();
    assertThat(second.get("items")).hasSize(2);
    assertThat(second.get("nextCursor").isNull()).isTrue();
    assertThat(second.get("items").get(1).get("title").asString()).startsWith("Welcome");
  }

  @Test
  void anAdminNoticeReachesEveryUser() {
    ApiClient user = register();
    ApiClient admin = new ApiClient(port);
    admin.login("admin@example.com", "admin-password");

    var response =
        admin.post(
            ApiPaths.ADMIN_NOTICES,
            Map.of(
                "title", "Maintenance tonight", "body", "From 22:00 to 23:00.", "link", "/shop"));
    assertThat(response.status()).isEqualTo(200);
    assertThat(response.json().get("recipients").asInt()).isGreaterThanOrEqualTo(4);

    JsonNode newest = user.get(ApiPaths.NOTIFICATIONS).json().get("items").get(0);
    assertThat(newest.get("title").asString()).isEqualTo("Maintenance tonight");
    assertThat(newest.get("link").asString()).isEqualTo("/shop");
  }

  @Test
  void noticesOnlyLinkInsideTheApp() {
    ApiClient admin = new ApiClient(port);
    admin.login("admin@example.com", "admin-password");
    for (String link : new String[] {"https://evil.example", "//evil.example", "/\\evil.example"}) {
      var response =
          admin.post(ApiPaths.ADMIN_NOTICES, Map.of("title", "t", "body", "", "link", link));
      assertThat(response.status()).as(link).isEqualTo(400);
    }
  }

  @Test
  void onlyNoticeSendCanSendNotices() {
    ApiClient support = new ApiClient(port);
    support.login("support@example.com", "support-password");
    assertThat(support.post(ApiPaths.ADMIN_NOTICES, Map.of("title", "t", "body", "")).status())
        .isEqualTo(403);
  }

  private ApiClient register() {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                "bell-" + UUID.randomUUID() + "@example.com",
                "password",
                PASSWORD,
                "displayName",
                "Bell Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static long unread(ApiClient client) {
    return client.get(ApiPaths.NOTIFICATIONS_UNREAD_COUNT).json().get("count").asLong();
  }

  private static String read(String id) {
    return ApiPaths.NOTIFICATION_READ.replace("{id}", id);
  }
}

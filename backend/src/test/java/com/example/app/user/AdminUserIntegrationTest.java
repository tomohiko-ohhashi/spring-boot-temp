package com.example.app.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import com.example.app.support.Mailbox;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class AdminUserIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Autowired Mailbox mailbox;

  @Test
  void theCurrentUserKnowsTheirPermissions() {
    assertThat(admin().get(ApiPaths.AUTH_ME).json().get("permissions").toString())
        .isEqualTo(
            "[\"USER_READ\",\"USER_WRITE\",\"PRODUCT_WRITE\",\"NOTICE_SEND\",\"AUDIT_READ\",\"SETTINGS_WRITE\"]");
    ApiClient user = login("user@example.com", "user-password");
    assertThat(user.get(ApiPaths.AUTH_ME).json().get("permissions").size()).isZero();
  }

  @Test
  void supportCanLookButNotChange() {
    ApiClient support = login("support@example.com", "support-password");
    assertThat(support.get(ApiPaths.ADMIN_USERS).status()).isEqualTo(200);
    assertThat(support.get(ApiPaths.ADMIN_ROLES).status()).isEqualTo(200);

    String id = register(newEmail()).get(ApiPaths.AUTH_ME).json().get("id").asString();
    assertThat(support.put(rolePath(id), Map.of("role", "SUPPORT")).status()).isEqualTo(403);
    assertThat(support.put(enabledPath(id), Map.of("enabled", false)).status()).isEqualTo(403);
  }

  @Test
  void aRoleChangeLogsTheUserOutAndAppliesAtTheNextLogin() {
    String email = newEmail();
    ApiClient user = register(email);
    String id = user.get(ApiPaths.AUTH_ME).json().get("id").asString();
    assertThat(user.get(ApiPaths.ADMIN_USERS).status()).isEqualTo(403);

    var response = admin().put(rolePath(id), Map.of("role", "SUPPORT"));
    assertThat(response.status()).isEqualTo(200);
    assertThat(response.json().get("role").asString()).isEqualTo("SUPPORT");

    assertThat(user.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    ApiClient again = login(email, PASSWORD);
    assertThat(again.get(ApiPaths.ADMIN_USERS).status()).isEqualTo(200);
  }

  @Test
  void aDisabledUserIsLoggedOutAndCannotLogIn() {
    String email = newEmail();
    ApiClient user = register(email);
    String id = user.get(ApiPaths.AUTH_ME).json().get("id").asString();
    ApiClient admin = admin();

    var disable = admin.put(enabledPath(id), Map.of("enabled", false));
    assertThat(disable.status()).isEqualTo(200);
    assertThat(disable.json().get("enabled").asBoolean()).isFalse();
    assertThat(user.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(401);

    assertThat(admin.put(enabledPath(id), Map.of("enabled", true)).status()).isEqualTo(200);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(200);
  }

  @Test
  void adminsCannotChangeThemselves() {
    ApiClient admin = admin();
    String id = admin.get(ApiPaths.AUTH_ME).json().get("id").asString();
    assertThat(admin.put(rolePath(id), Map.of("role", "USER")).status()).isEqualTo(409);
    assertThat(admin.put(enabledPath(id), Map.of("enabled", false)).status()).isEqualTo(409);
    assertThat(admin.get(ApiPaths.AUTH_ME).json().get("role").asString()).isEqualTo("ADMIN");
  }

  @Test
  void rolesListTheirPermissions() {
    var roles = admin().get(ApiPaths.ADMIN_ROLES).json();
    assertThat(roles.toString())
        .contains("\"name\":\"SUPPORT\"", "\"permissions\":[\"USER_READ\"]");
  }

  @Test
  void searchFiltersByTextRoleAndStatus() {
    String marker = "find-" + UUID.randomUUID();
    String email = marker + "@example.com";
    String id = register(email).get(ApiPaths.AUTH_ME).json().get("id").asString();
    ApiClient admin = admin();

    JsonNode byText = admin.get(ApiPaths.ADMIN_USERS + "?q=" + marker.toUpperCase()).json();
    assertThat(byText.get("totalElements").asLong()).isEqualTo(1);
    assertThat(byText.get("content").get(0).get("email").asString()).isEqualTo(email);

    JsonNode supports = admin.get(ApiPaths.ADMIN_USERS + "?role=SUPPORT").json();
    supports
        .get("content")
        .forEach(user -> assertThat(user.get("role").asString()).isEqualTo("SUPPORT"));
    assertThat(supports.toString()).contains("support@example.com");

    admin.put(enabledPath(id), Map.of("enabled", false));
    JsonNode disabled = admin.get(ApiPaths.ADMIN_USERS + "?enabled=false&q=" + marker).json();
    assertThat(disabled.get("totalElements").asLong()).isEqualTo(1);
    JsonNode enabled = admin.get(ApiPaths.ADMIN_USERS + "?enabled=true&q=" + marker).json();
    assertThat(enabled.get("totalElements").asLong()).isZero();
  }

  @Test
  void theDetailShowsTheLastLoginAndDevices() {
    String email = newEmail();
    ApiClient user = register(email);
    String id = user.get(ApiPaths.AUTH_ME).json().get("id").asString();
    login(email, PASSWORD);

    var detail = login("support@example.com", "support-password").get(userPath(id));
    assertThat(detail.status()).isEqualTo(200);
    assertThat(detail.json().get("user").get("lastLoginAt").isNull()).isFalse();
    assertThat(detail.json().get("sessions").size()).isEqualTo(2);
    assertThat(admin().get(userPath(UUID.randomUUID().toString())).status()).isEqualTo(404);
  }

  @Test
  void anAdminCanLogSomeoneOutEverywhere() {
    String email = newEmail();
    ApiClient phone = register(email);
    ApiClient laptop = login(email, PASSWORD);
    String id = phone.get(ApiPaths.AUTH_ME).json().get("id").asString();

    ApiClient support = login("support@example.com", "support-password");
    assertThat(support.delete(sessionsPath(id)).status()).isEqualTo(403);

    ApiClient admin = admin();
    assertThat(admin.delete(sessionsPath(id)).status()).isEqualTo(204);
    assertThat(phone.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(laptop.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);

    String self = admin.get(ApiPaths.AUTH_ME).json().get("id").asString();
    assertThat(admin.delete(sessionsPath(self)).status()).isEqualTo(409);
  }

  @Test
  void anAdminCanEmailAResetLinkButNeverSetsThePassword() {
    String email = newEmail();
    String id = register(email).get(ApiPaths.AUTH_ME).json().get("id").asString();
    mailbox.latestTo(email);
    ApiClient admin = admin();

    assertThat(admin.post(resetPath(id), null).status()).isEqualTo(202);
    assertThat(mailbox.latestTo(email).subject()).isEqualTo("Reset your password");
    assertThat(admin.post(resetPath(id), null).status()).isEqualTo(429);
    assertThat(login("support@example.com", "support-password").post(resetPath(id), null).status())
        .isEqualTo(403);

    String other = register(newEmail()).get(ApiPaths.AUTH_ME).json().get("id").asString();
    admin.put(enabledPath(other), Map.of("enabled", false));
    assertThat(admin.post(resetPath(other), null).status()).isEqualTo(409);
  }

  private ApiClient admin() {
    return login("admin@example.com", "admin-password");
  }

  private ApiClient login(String email, String password) {
    ApiClient client = new ApiClient(port);
    assertThat(client.login(email, password).status()).isEqualTo(200);
    return client;
  }

  private ApiClient register(String email) {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                email,
                "password",
                PASSWORD,
                "displayName",
                "Admin Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String userPath(String id) {
    return ApiPaths.ADMIN_USER.replace("{id}", id);
  }

  private static String sessionsPath(String id) {
    return ApiPaths.ADMIN_USER_SESSIONS.replace("{id}", id);
  }

  private static String resetPath(String id) {
    return ApiPaths.ADMIN_USER_PASSWORD_RESET.replace("{id}", id);
  }

  private static String rolePath(String id) {
    return ApiPaths.ADMIN_USER_ROLE.replace("{id}", id);
  }

  private static String enabledPath(String id) {
    return ApiPaths.ADMIN_USER_ENABLED.replace("{id}", id);
  }

  private static String newEmail() {
    return "admin-test-" + UUID.randomUUID() + "@example.com";
  }
}

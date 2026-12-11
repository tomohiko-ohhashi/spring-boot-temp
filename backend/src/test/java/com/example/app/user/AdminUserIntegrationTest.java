package com.example.app.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

@IntegrationTest
class AdminUserIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Test
  void theCurrentUserKnowsTheirPermissions() {
    assertThat(admin().get(ApiPaths.AUTH_ME).json().get("permissions").toString())
        .isEqualTo("[\"USER_READ\",\"USER_WRITE\",\"PRODUCT_WRITE\"]");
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
            Map.of("email", email, "password", PASSWORD, "displayName", "Admin Test"));
    assertThat(response.status()).isEqualTo(201);
    return client;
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

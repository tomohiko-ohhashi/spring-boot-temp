package com.example.app.auth;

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
import org.springframework.data.redis.core.StringRedisTemplate;

@IntegrationTest
class AccountIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Autowired Mailbox mailbox;

  @Autowired StringRedisTemplate redis;

  @Test
  void theDisplayNameCanBeChanged() {
    ApiClient client = register(newEmail());
    var response = client.put(ApiPaths.ACCOUNT_PROFILE, Map.of("displayName", "  New Name "));
    assertThat(response.status()).isEqualTo(200);
    assertThat(response.json().get("displayName").asString()).isEqualTo("New Name");
    assertThat(client.get(ApiPaths.AUTH_ME).json().get("displayName").asString())
        .isEqualTo("New Name");
  }

  @Test
  void theLanguageComesFromSignUpAndCanBeChanged() {
    String email = newEmail();
    ApiClient japanese = new ApiClient(port).acceptLanguage("ja-JP,ja;q=0.9,en;q=0.8");
    var registered =
        japanese.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                email,
                "password",
                PASSWORD,
                "displayName",
                "Language Test",
                "acceptTerms",
                true));
    assertThat(registered.status()).isEqualTo(201);
    assertThat(registered.json().get("locale").asString()).isEqualTo("ja");

    var changed = japanese.put(ApiPaths.ACCOUNT_LOCALE, Map.of("locale", "en"));
    assertThat(changed.status()).isEqualTo(200);
    assertThat(changed.json().get("locale").asString()).isEqualTo("en");
    assertThat(japanese.get(ApiPaths.AUTH_ME).json().get("locale").asString()).isEqualTo("en");

    var unsupported = japanese.put(ApiPaths.ACCOUNT_LOCALE, Map.of("locale", "fr"));
    assertThat(unsupported.status()).isEqualTo(400);
    assertThat(unsupported.json().at("/errors/locale").isMissingNode()).isFalse();
  }

  @Test
  void anUnsupportedBrowserLanguageSignsUpInEnglish() {
    ApiClient french = new ApiClient(port).acceptLanguage("fr-FR,fr;q=0.9");
    var registered =
        french.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                newEmail(),
                "password",
                PASSWORD,
                "displayName",
                "Language Test",
                "acceptTerms",
                true));
    assertThat(registered.json().get("locale").asString()).isEqualTo("en");
  }

  @Test
  void changingThePasswordKeepsThisDeviceAndLogsOutTheOthers() {
    String email = newEmail();
    ApiClient client = register(email);
    ApiClient otherDevice = new ApiClient(port);
    otherDevice.login(email, PASSWORD);

    var response =
        client.put(
            ApiPaths.ACCOUNT_PASSWORD,
            Map.of("currentPassword", PASSWORD, "newPassword", "a-brand-new-password"));
    assertThat(response.status()).isEqualTo(204);

    assertThat(client.get(ApiPaths.AUTH_ME).status()).isEqualTo(200);
    assertThat(otherDevice.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(new ApiClient(port).login(email, "a-brand-new-password").status()).isEqualTo(200);
    assertThat(mailbox.latestTo(email).subject()).isEqualTo("Your password was changed");
  }

  @Test
  void aWrongCurrentPasswordIsAFieldErrorAndCountsTowardsTheLockout() {
    ApiClient client = register(newEmail());
    Map<String, String> body = Map.of("currentPassword", "wrong", "newPassword", "whatever-12345");

    var response = client.put(ApiPaths.ACCOUNT_PASSWORD, body);
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().get("type").asString())
        .isEqualTo("urn:problem-type:validation-failed");
    assertThat(response.json().at("/errors/currentPassword").asString())
        .isEqualTo("The password is not correct.");

    for (int i = 1; i < 5; i++) {
      client.put(ApiPaths.ACCOUNT_PASSWORD, body);
    }
    assertThat(client.put(ApiPaths.ACCOUNT_PASSWORD, body).status()).isEqualTo(429);
  }

  @Test
  void theNewEmailAddressIsUsedOnlyAfterItsLinkIsOpened() {
    String oldEmail = newEmail();
    String newEmail = newEmail();
    ApiClient client = register(oldEmail);

    var request =
        client.post(
            ApiPaths.ACCOUNT_EMAIL,
            Map.of("newEmail", newEmail.toUpperCase(), "currentPassword", PASSWORD));
    assertThat(request.status()).isEqualTo(202);
    assertThat(client.get(ApiPaths.AUTH_ME).json().get("email").asString()).isEqualTo(oldEmail);

    Mailbox.Email mail = mailbox.latestTo(newEmail);
    assertThat(mail.subject()).isEqualTo("Confirm your new email address");
    var confirm =
        new ApiClient(port).post(ApiPaths.ACCOUNT_EMAIL_CONFIRM, Map.of("token", mail.token()));
    assertThat(confirm.status()).isEqualTo(204);

    // Every session ends; the old address is told and no longer logs in.
    assertThat(client.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(mailbox.latestTo(oldEmail).subject()).isEqualTo("Your email address was changed");
    assertThat(new ApiClient(port).login(oldEmail, PASSWORD).status()).isEqualTo(401);
    var login = new ApiClient(port).login(newEmail, PASSWORD);
    assertThat(login.status()).isEqualTo(200);
    assertThat(login.json().get("emailVerified").asBoolean()).isTrue();
  }

  @Test
  void anAddressThatIsTakenIsAConflict() {
    String taken = newEmail();
    register(taken);
    ApiClient client = register(newEmail());
    var response =
        client.post(ApiPaths.ACCOUNT_EMAIL, Map.of("newEmail", taken, "currentPassword", PASSWORD));
    assertThat(response.status()).isEqualTo(409);
    assertThat(mailbox.countTo(taken)).isEqualTo(1); // only its own confirmation email
  }

  @Test
  void deletingTheAccountRemovesItsDataAndLogsOut() {
    String email = newEmail();
    ApiClient client = register(email);
    ApiClient otherDevice = new ApiClient(port);
    otherDevice.login(email, PASSWORD);
    assertThat(client.post(ApiPaths.NOTES, Map.of("title", "Mine", "body", "")).status())
        .isEqualTo(201);
    String cartKey = "cart:" + client.get(ApiPaths.AUTH_ME).json().get("id").asString();
    redis.opsForHash().put(cartKey, UUID.randomUUID().toString(), "1");

    var response = client.post(ApiPaths.ACCOUNT_DELETE, Map.of("currentPassword", PASSWORD));
    assertThat(response.status()).isEqualTo(204);

    assertThat(client.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(otherDevice.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(401);
    assertThat(redis.hasKey(cartKey)).isFalse();
    // The address is free again.
    assertThat(register(email).get(ApiPaths.NOTES).json().get("items").size()).isZero();
  }

  @Test
  void theOnlyAdminCannotDeleteTheirAccount() {
    ApiClient admin = new ApiClient(port);
    admin.login("admin@example.com", "admin-password");
    var response = admin.post(ApiPaths.ACCOUNT_DELETE, Map.of("currentPassword", "admin-password"));
    assertThat(response.status()).isEqualTo(409);
    assertThat(admin.get(ApiPaths.AUTH_ME).status()).isEqualTo(200);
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
                "Account Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String newEmail() {
    return "account-" + UUID.randomUUID() + "@example.com";
  }
}

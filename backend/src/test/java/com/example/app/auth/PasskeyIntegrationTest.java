package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

/**
 * The parts of the passkey ceremonies that need no authenticator. The whole flow, with Chromium's
 * virtual authenticator, is in the Playwright tests.
 */
@IntegrationTest
class PasskeyIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Test
  void addingAPasskeyNeedsThePasswordAndNamesTheUser() {
    String email = newEmail();
    ApiClient client = register(email);

    assertThat(
            client
                .post(ApiPaths.ACCOUNT_PASSKEY_OPTIONS, Map.of("currentPassword", "wrong"))
                .status())
        .isEqualTo(400);
    var options =
        client.post(ApiPaths.ACCOUNT_PASSKEY_OPTIONS, Map.of("currentPassword", PASSWORD));
    assertThat(options.status()).isEqualTo(200);
    var json = options.json();
    assertThat(json.at("/rp/id").asString()).isEqualTo("localhost");
    assertThat(json.at("/user/name").asString()).isEqualTo(email);
    assertThat(json.at("/user/displayName").asString()).isEqualTo("Passkey Test");
    assertThat(json.at("/authenticatorSelection/userVerification").asString())
        .isEqualTo("required");
    assertThat(json.at("/authenticatorSelection/residentKey").asString()).isEqualTo("required");
    assertThat(json.get("challenge").asString()).hasSizeGreaterThanOrEqualTo(43);
  }

  @Test
  void aPasskeyWithoutOptionsIsRefused() {
    ApiClient client = register(newEmail());
    var response =
        client.post(
            ApiPaths.ACCOUNT_PASSKEYS,
            Map.of("credential", Map.of("id", "abc"), "label", "Laptop"));
    assertThat(response.status()).isEqualTo(409);
  }

  @Test
  void aBrokenAnswerIsAFieldError() {
    ApiClient client = register(newEmail());
    client.post(ApiPaths.ACCOUNT_PASSKEY_OPTIONS, Map.of("currentPassword", PASSWORD));
    var response =
        client.post(
            ApiPaths.ACCOUNT_PASSKEYS,
            Map.of("credential", Map.of("id", "abc"), "label", "Laptop"));
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().at("/errors/credential").asString()).contains("could not be");
  }

  @Test
  void loginOptionsNameNoUserAndAnUnknownPasskeyIsRefused() {
    ApiClient browser = new ApiClient(port);
    var options = browser.post(ApiPaths.AUTH_PASSKEY_OPTIONS, Map.of());
    assertThat(options.status()).isEqualTo(200);
    assertThat(options.json().get("rpId").asString()).isEqualTo("localhost");
    assertThat(options.json().at("/allowCredentials").size()).isZero();
    assertThat(options.json().get("userVerification").asString()).isEqualTo("required");

    var login =
        browser.post(
            ApiPaths.AUTH_PASSKEY,
            Map.of(
                "credential",
                Map.of(
                    "id", "AAAA",
                    "rawId", "AAAA",
                    "type", "public-key",
                    "response",
                        Map.of(
                            "clientDataJSON", "AAAA",
                            "authenticatorData", "AAAA",
                            "signature", "AAAA"),
                    "clientExtensionResults", Map.of())));
    assertThat(login.status()).isEqualTo(401);
    assertThat(login.json().get("type").asString())
        .isEqualTo("urn:problem-type:invalid-credentials");
    assertThat(browser.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
  }

  @Test
  void theListStartsEmptyAndUnknownPasskeysAreNotFound() {
    ApiClient client = register(newEmail());
    assertThat(client.get(ApiPaths.ACCOUNT_PASSKEYS).json().size()).isZero();
    assertThat(client.delete(ApiPaths.ACCOUNT_PASSKEY.replace("{id}", "AAAA")).status())
        .isEqualTo(404);
    assertThat(client.delete(ApiPaths.ACCOUNT_PASSKEY.replace("{id}", "!!")).status())
        .isEqualTo(404);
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
                "Passkey Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String newEmail() {
    return "passkey-" + UUID.randomUUID() + "@example.com";
  }
}

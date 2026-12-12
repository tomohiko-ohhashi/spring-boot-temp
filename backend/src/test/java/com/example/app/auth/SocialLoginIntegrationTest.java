package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import com.example.app.support.Mailbox;
import com.example.app.support.MockOidc;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** Social login all the way through, with the mock OpenID Connect provider from Testcontainers. */
@IntegrationTest
class SocialLoginIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Autowired Mailbox mailbox;

  @Test
  void aFirstLoginMakesAnAccountWithoutAPassword() throws Exception {
    String person = newName();
    String email = person + "@example.com";
    Map<String, Object> claims = Map.of("email", email, "email_verified", true, "name", "Ada S");

    var providers = new ApiClient(port).get(ApiPaths.AUTH_SOCIAL).json();
    assertThat(providers.get(0).get("id").asString()).isEqualTo("oidc");

    ApiClient browser = new ApiClient(port);
    assertThat(socialLogin(browser, person, claims, "/notes")).isEqualTo("/notes");
    var me = browser.get(ApiPaths.AUTH_ME).json();
    assertThat(me.get("email").asString()).isEqualTo(email);
    assertThat(me.get("displayName").asString()).isEqualTo("Ada S");
    assertThat(me.get("hasPassword").asBoolean()).isFalse();
    assertThat(me.get("emailVerified").asBoolean()).isTrue();
    // Agreeing to the terms comes next, in the app.
    assertThat(browser.get(ApiPaths.ACCOUNT_TERMS).json().get("accepted").asBoolean()).isFalse();

    // No password to log in with, and settings that ask for one say how to set it.
    assertThat(new ApiClient(port).login(email, "").status()).isEqualTo(400);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(401);
    var setup =
        browser.post(ApiPaths.ACCOUNT_MFA_SETUP, Map.of("currentPassword", "anything at all"));
    assertThat(setup.status()).isEqualTo(400);
    assertThat(setup.json().at("/errors/currentPassword").asString())
        .startsWith("You have no password yet.");

    // The only way in cannot be unlinked.
    assertThat(browser.get(ApiPaths.ACCOUNT_SOCIAL).json().get(0).get("email").asString())
        .isEqualTo(email);
    assertThat(browser.delete(ApiPaths.ACCOUNT_SOCIAL + "/oidc").status()).isEqualTo(409);

    // The same person again is the same account; no "next" goes to the home page.
    ApiClient again = new ApiClient(port);
    assertThat(socialLogin(again, person, claims, null)).isEqualTo("/");
    assertThat(again.get(ApiPaths.AUTH_ME).json().get("id").asString())
        .isEqualTo(me.get("id").asString());
  }

  @Test
  void anAddressThatIsTakenOrUnverifiedMakesNoAccount() throws Exception {
    String email = newName() + "@example.com";
    register(email);

    ApiClient browser = new ApiClient(port);
    Map<String, Object> taken = Map.of("email", email, "email_verified", true);
    assertThat(socialLogin(browser, newName(), taken, null))
        .isEqualTo("/login?socialError=email-taken");
    assertThat(browser.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);

    Map<String, Object> unverified = Map.of("email", newName() + "@example.com");
    assertThat(socialLogin(browser, newName(), unverified, null))
        .isEqualTo("/login?socialError=no-email");
    assertThat(browser.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
  }

  @Test
  void aLinkedLoginAsksForTheCodeWhenTwoFactorIsOn() throws Exception {
    String email = newName() + "@example.com";
    ApiClient owner = register(email);
    String person = newName();

    assertThat(link(owner, person)).isEqualTo("/account?social=linked");
    assertThat(owner.get(ApiPaths.AUTH_ME).json().get("email").asString()).isEqualTo(email);
    assertThat(owner.get(ApiPaths.ACCOUNT_SOCIAL).json().get(0).get("provider").asString())
        .isEqualTo("oidc");
    assertThat(mailbox.latestTo(email).subject()).isEqualTo("Test login (mock) login was linked");

    // The same person cannot be linked to a second account.
    ApiClient other = register(newName() + "@example.com");
    assertThat(link(other, person)).isEqualTo("/account?socialError=in-use");

    byte[] secret = turnOnTwoFactor(owner);
    ApiClient browser = new ApiClient(port);
    assertThat(socialLogin(browser, person, Map.of(), "/notes"))
        .isEqualTo("/login?step=code&next=/notes");
    assertThat(browser.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    var wrong = browser.post(ApiPaths.AUTH_SOCIAL_CODE, Map.of("code", "000000"));
    assertThat(wrong.status()).isEqualTo(400);
    assertThat(wrong.json().at("/errors/code").asString()).isEqualTo("The code is not correct.");
    var right = browser.post(ApiPaths.AUTH_SOCIAL_CODE, Map.of("code", code(secret, 1)));
    assertThat(right.status()).isEqualTo(200);
    assertThat(browser.get(ApiPaths.AUTH_ME).json().get("email").asString()).isEqualTo(email);
    // Used up.
    assertThat(browser.post(ApiPaths.AUTH_SOCIAL_CODE, Map.of("code", "000000")).status())
        .isEqualTo(400);

    // The password is another way in, so it can go.
    assertThat(owner.delete(ApiPaths.ACCOUNT_SOCIAL + "/oidc").status()).isEqualTo(204);
    assertThat(owner.get(ApiPaths.ACCOUNT_SOCIAL).json().size()).isZero();
    assertThat(mailbox.latestTo(email).subject()).isEqualTo("Test login (mock) login was unlinked");
  }

  @Test
  void aCodeWithoutASocialLoginIsTurnedAway() {
    var response = new ApiClient(port).post(ApiPaths.AUTH_SOCIAL_CODE, Map.of("code", "123456"));
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().at("/errors/code").asString())
        .isEqualTo("That took too long. Log in again.");
  }

  @Test
  void providersThatAreOffAreNotFound() {
    ApiClient client = register(newName() + "@example.com");
    assertThat(client.post(ApiPaths.ACCOUNT_SOCIAL + "/google", Map.of()).status()).isEqualTo(404);
    assertThat(client.post(ApiPaths.ACCOUNT_SOCIAL + "/nope", Map.of()).status()).isEqualTo(404);
    assertThat(client.delete(ApiPaths.ACCOUNT_SOCIAL + "/github").status()).isEqualTo(404);
    assertThat(new ApiClient(port).get(ApiPaths.AUTH_SOCIAL_START + "/google").status())
        .isEqualTo(404);
  }

  /** Start, log in at the provider, come back: where the app sends the browser in the end. */
  private String socialLogin(
      ApiClient browser, String person, Map<String, Object> claims, String next) throws Exception {
    String start = ApiPaths.AUTH_SOCIAL_START + "/oidc" + (next == null ? "" : "?next=" + next);
    return comeBack(browser, browser.get(start), person, claims);
  }

  private String link(ApiClient browser, String person) throws Exception {
    var started = browser.post(ApiPaths.ACCOUNT_SOCIAL + "/oidc", Map.of());
    assertThat(started.status()).isEqualTo(200);
    return comeBack(browser, browser.get(started.json().get("url").asString()), person, Map.of());
  }

  /** Where the browser is: the app sends it back to the same address. */
  private String site() {
    return "http://localhost:" + port;
  }

  private String comeBack(
      ApiClient browser, ApiClient.Response toProvider, String person, Map<String, Object> claims)
      throws Exception {
    assertThat(toProvider.status()).isEqualTo(302);
    URI callback = MockOidc.logIn(location(toProvider), person, claims);
    assertThat(callback.toString()).startsWith(site() + ApiPaths.AUTH_SOCIAL_CALLBACK + "/oidc?");
    // Decoded: the client encodes the query again.
    var back = browser.get(callback.getPath() + "?" + callback.getQuery());
    assertThat(back.status()).isEqualTo(302);
    return location(back);
  }

  private static String location(ApiClient.Response response) {
    return response.headers().getLocation().toString();
  }

  private byte[] turnOnTwoFactor(ApiClient client) {
    var setup = client.post(ApiPaths.ACCOUNT_MFA_SETUP, Map.of("currentPassword", PASSWORD));
    byte[] secret = base32(setup.json().get("secret").asString());
    assertThat(client.post(ApiPaths.ACCOUNT_MFA_ENABLE, Map.of("code", code(secret, 0))).status())
        .isEqualTo(200);
    return secret;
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
                "Social Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String code(byte[] secret, int offset) {
    return Totp.code(secret, Totp.step(Instant.now()) + offset);
  }

  private static byte[] base32(String text) {
    String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int buffer = 0;
    int bits = 0;
    for (char c : text.toCharArray()) {
      buffer = (buffer << 5) | alphabet.indexOf(c);
      bits += 5;
      if (bits >= 8) {
        out.write((buffer >> (bits - 8)) & 0xff);
        bits -= 8;
      }
    }
    return out.toByteArray();
  }

  private static String newName() {
    return "social-" + UUID.randomUUID();
  }
}

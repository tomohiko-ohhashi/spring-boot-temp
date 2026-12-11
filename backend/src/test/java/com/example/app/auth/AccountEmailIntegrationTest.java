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

@IntegrationTest
class AccountEmailIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Autowired Mailbox mailbox;

  @Test
  void registrationSendsAConfirmationLinkThatWorksOnce() {
    String email = newEmail();
    ApiClient client = register(email);
    assertThat(client.get(ApiPaths.AUTH_ME).json().get("emailVerified").asBoolean()).isFalse();

    Mailbox.Email mail = mailbox.latestTo(email);
    assertThat(mail.subject()).isEqualTo("Confirm your email address");
    assertThat(mail.text()).contains("/verify-email?token=");
    assertThat(mail.html())
        .contains("Confirm email address")
        .contains("/verify-email?token=" + mail.token());

    // The link is opened in a browser that is not logged in.
    ApiClient browser = new ApiClient(port);
    var confirm = browser.post(ApiPaths.AUTH_VERIFY_EMAIL, Map.of("token", mail.token()));
    assertThat(confirm.status()).isEqualTo(204);
    assertThat(client.get(ApiPaths.AUTH_ME).json().get("emailVerified").asBoolean()).isTrue();

    var again = browser.post(ApiPaths.AUTH_VERIFY_EMAIL, Map.of("token", mail.token()));
    assertThat(again.status()).isEqualTo(400);
    assertThat(again.json().get("type").asString()).isEqualTo("urn:problem-type:invalid-link");
  }

  @Test
  void resendingRightAwayIsRefused() {
    String email = newEmail();
    ApiClient client = register(email);
    mailbox.latestTo(email);

    assertThat(client.post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND, null).status()).isEqualTo(429);
    assertThat(mailbox.countTo(email)).isEqualTo(1);
    assertThat(new ApiClient(port).post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND, null).status())
        .isEqualTo(401);
  }

  @Test
  void passwordResetSetsANewPasswordAndEndsEverySession() {
    String email = newEmail();
    ApiClient oldDevice = register(email);

    ApiClient browser = new ApiClient(port);
    assertThat(browser.post(ApiPaths.AUTH_PASSWORD_RESET, Map.of("email", email)).status())
        .isEqualTo(204);
    Mailbox.Email mail = mailbox.latestTo(email);
    assertThat(mail.subject()).isEqualTo("Reset your password");

    var reset =
        browser.post(
            ApiPaths.AUTH_PASSWORD_RESET_CONFIRM,
            Map.of("token", mail.token(), "newPassword", "a-brand-new-password"));
    assertThat(reset.status()).isEqualTo(204);

    assertThat(oldDevice.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(401);
    var login = new ApiClient(port).login(email, "a-brand-new-password");
    assertThat(login.status()).isEqualTo(200);
    // Opening the link proved the address works.
    assertThat(login.json().get("emailVerified").asBoolean()).isTrue();

    var reuse =
        browser.post(
            ApiPaths.AUTH_PASSWORD_RESET_CONFIRM,
            Map.of("token", mail.token(), "newPassword", "yet-another-password"));
    assertThat(reuse.status()).isEqualTo(400);
  }

  @Test
  void passwordResetDoesNotRevealWhetherAnAccountExists() {
    String unknown = newEmail();
    var response = new ApiClient(port).post(ApiPaths.AUTH_PASSWORD_RESET, Map.of("email", unknown));
    assertThat(response.status()).isEqualTo(204);
    assertThat(mailbox.countTo(unknown)).isZero();
  }

  @Test
  void aMadeUpTokenIsRejected() {
    var response =
        new ApiClient(port)
            .post(
                ApiPaths.AUTH_PASSWORD_RESET_CONFIRM,
                Map.of("token", "not-a-real-token", "newPassword", "a-brand-new-password"));
    assertThat(response.status()).isEqualTo(400);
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
                "Mail Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String newEmail() {
    return "mail-" + UUID.randomUUID() + "@example.com";
  }
}

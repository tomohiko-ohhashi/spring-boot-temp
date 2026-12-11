package com.example.app.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MailTemplatesTest {

  private static final Map<String, String> MODEL =
      Map.of(
          "subject", "Subject",
          "appName", "Acme",
          "siteUrl", "https://app.example.com/",
          "to", "ada@example.com",
          "name", "<b>Ada</b>",
          "link", "https://app.example.com/x?token=abc",
          "expiresIn", "1 hour",
          "currentEmail", "old@example.com",
          "newEmail", "new@example.com",
          "message", "Something <i>changed</i>.");

  private final MailTemplates templates = new MailTemplates();

  @ParameterizedTest
  @ValueSource(
      strings = {
        "verify-email",
        "reset-password",
        "confirm-new-email",
        "email-changed",
        "security-notice"
      })
  void everyTemplateRendersBothPartsAndEscapesValuesInHtml(String name) {
    MailTemplates.Rendered body = templates.render(name, MODEL);

    assertThat(body.html())
        .startsWith("<!DOCTYPE html>")
        .contains("&lt;b&gt;Ada&lt;/b&gt;", "Acme", "ada@example.com")
        .doesNotContain("<b>Ada</b>", "data-th-", "${");
    assertThat(body.text())
        .startsWith("Hello <b>Ada</b>,")
        .contains("ada@example.com")
        .doesNotContain("[(", "[#", "<table");
  }

  @ParameterizedTest
  @ValueSource(strings = {"verify-email", "reset-password", "confirm-new-email"})
  void linkEmailsCarryTheLinkInBothParts(String name) {
    MailTemplates.Rendered body = templates.render(name, MODEL);

    assertThat(body.html()).contains("href=\"https://app.example.com/x?token=abc\"");
    assertThat(body.text()).contains("https://app.example.com/x?token=abc");
  }
}

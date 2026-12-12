package com.example.app.mail;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.TestMessages;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

  private final MailTemplates templates = new MailTemplates(TestMessages.create());

  @ParameterizedTest
  @CsvSource({
    "verify-email, en, 'Hello <b>Ada</b>,'",
    "reset-password, en, 'Hello <b>Ada</b>,'",
    "confirm-new-email, en, 'Hello <b>Ada</b>,'",
    "email-changed, en, 'Hello <b>Ada</b>,'",
    "security-notice, en, 'Hello <b>Ada</b>,'",
    "verify-email, ja, <b>Ada</b> さん",
    "reset-password, ja, <b>Ada</b> さん",
    "confirm-new-email, ja, <b>Ada</b> さん",
    "email-changed, ja, <b>Ada</b> さん",
    "security-notice, ja, <b>Ada</b> さん"
  })
  void everyTemplateRendersBothPartsAndEscapesValuesInHtml(
      String name, String language, String greeting) {
    MailTemplates.Rendered body = templates.render(name, Locale.forLanguageTag(language), MODEL);

    assertThat(body.html())
        .startsWith("<!DOCTYPE html>")
        .contains("lang=\"" + language + "\"", "&lt;b&gt;Ada&lt;/b&gt;", "Acme", "ada@example.com")
        .doesNotContain("<b>Ada</b>", "data-th-", "${", "#{", "??");
    assertThat(body.text())
        .startsWith(greeting)
        .contains("ada@example.com")
        .doesNotContain("[(", "[#", "<table", "??");
  }

  @Test
  void japaneseEmailsAreInJapanese() {
    Map<String, String> model = new HashMap<>(MODEL);
    model.put("expiresIn", "24時間");
    MailTemplates.Rendered body = templates.render("verify-email", Locale.JAPANESE, model);

    assertThat(body.html()).contains("メールアドレスを確認する", "24時間で期限が切れます");
    assertThat(body.text()).contains("このリンクを開いて");
  }

  @ParameterizedTest
  @ValueSource(strings = {"verify-email", "reset-password", "confirm-new-email"})
  void linkEmailsCarryTheLinkInBothParts(String name) {
    MailTemplates.Rendered body = templates.render(name, Locale.ENGLISH, MODEL);

    assertThat(body.html()).contains("href=\"https://app.example.com/x?token=abc\"");
    assertThat(body.text()).contains("https://app.example.com/x?token=abc");
  }
}

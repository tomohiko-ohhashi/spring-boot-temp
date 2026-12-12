package com.example.app.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

/** Error details are in the request's language (Accept-Language), English when it is neither. */
@IntegrationTest
class LanguageIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Test
  void securityProblemsFollowTheRequest() {
    assertThat(detail(new ApiClient(port).acceptLanguage("ja").get(ApiPaths.NOTES)))
        .isEqualTo("続けるにはログインしてください。");
    assertThat(
            detail(
                new ApiClient(port)
                    .acceptLanguage("ja-JP,ja;q=0.9")
                    .login("user@example.com", "wrong-password")))
        .isEqualTo("メールアドレスかパスワードがちがいます。");
  }

  @Test
  void problemsFromControllersFollowTheRequest() {
    ApiClient user = new ApiClient(port).acceptLanguage("ja-JP");
    user.login("user@example.com", "user-password");

    assertThat(detail(user.get(ApiPaths.NOTES + "/" + UUID.randomUUID()))).isEqualTo("メモが見つかりません。");
  }

  @Test
  void validationMessagesFollowTheRequestToo() {
    ApiClient user = new ApiClient(port).acceptLanguage("ja");
    user.login("user@example.com", "user-password");

    JsonNode problem = user.post(ApiPaths.NOTES, Map.of("title", " ", "body", "")).json();

    assertThat(problem.get("detail").asString()).isEqualTo("入力に誤りがあります。");
    // Hibernate Validator's own Japanese, not English and not a third language.
    assertThat(problem.at("/errors/title").asString()).isEqualTo("空白は許可されていません");
  }

  @Test
  void anUnsupportedLanguageGetsEnglish() {
    ApiClient user = new ApiClient(port).acceptLanguage("fr-FR,fr;q=0.9");
    user.login("user@example.com", "user-password");

    assertThat(detail(user.get(ApiPaths.NOTES + "/" + UUID.randomUUID())))
        .isEqualTo("Note not found.");
    JsonNode problem = user.post(ApiPaths.NOTES, Map.of("title", " ", "body", "")).json();
    assertThat(problem.at("/errors/title").asString()).isEqualTo("must not be blank");
  }

  private static String detail(ApiClient.Response response) {
    return response.json().get("detail").asString();
  }
}

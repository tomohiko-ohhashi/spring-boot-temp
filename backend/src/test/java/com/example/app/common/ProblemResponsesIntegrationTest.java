package com.example.app.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

/** Every error, wherever it comes from, is a problem with a type. */
@IntegrationTest
class ProblemResponsesIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Test
  void notLoggedIn() {
    assertProblem(new ApiClient(port).get(ApiPaths.NOTES), 401, Problems.UNAUTHENTICATED);
  }

  @Test
  void wrongPassword() {
    assertProblem(
        new ApiClient(port).login("user@example.com", "wrong-password"),
        401,
        Problems.INVALID_CREDENTIALS);
  }

  @Test
  void notAnAdmin() {
    ApiClient user = new ApiClient(port);
    user.login("user@example.com", "user-password");
    assertProblem(user.get(ApiPaths.ADMIN_USERS), 403, Problems.FORBIDDEN);
  }

  @Test
  void missingCsrfToken() {
    ApiClient user = new ApiClient(port);
    user.login("user@example.com", "user-password");
    assertProblem(
        user.postWithoutCsrf(ApiPaths.NOTES, Map.of("title", "t", "body", "")),
        403,
        Problems.CSRF_TOKEN_INVALID);
  }

  @Test
  void wrongMethodGetsATypeFromItsStatus() {
    ApiClient user = new ApiClient(port);
    user.login("user@example.com", "user-password");
    assertProblem(user.put(ApiPaths.PRODUCTS, Map.of()), 405, "method-not-allowed");
  }

  @Test
  void openApiDeclaresTheProblemFormat() {
    JsonNode docs = new ApiClient(port).get(ApiPaths.OPENAPI_DOCS).json();
    assertThat(docs.at("/components/schemas/Problem/required").toString()).contains("type");
    assertThat(
            docs.at("/paths/~1api~1notes/get/responses/4XX/content")
                .has("application/problem+json"))
        .isTrue();
  }

  private static void assertProblem(ApiClient.Response response, int status, String type) {
    assertThat(response.status()).isEqualTo(status);
    assertThat(response.headers().getContentType()).hasToString("application/problem+json");
    assertThat(response.json().get("type").asString()).isEqualTo(Problems.TYPE_PREFIX + type);
    assertThat(response.json().get("status").asInt()).isEqualTo(status);
  }
}

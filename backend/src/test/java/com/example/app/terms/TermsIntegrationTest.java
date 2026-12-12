package com.example.app.terms;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class TermsIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Value("${app.terms.version}")
  String currentVersion;

  @Autowired JdbcClient jdbc;

  @Test
  void registeringAgreesToTheCurrentTerms() {
    ApiClient client = register(newEmail());

    var status = client.get(ApiPaths.ACCOUNT_TERMS).json();
    assertThat(status.get("version").asString()).isEqualTo(currentVersion);
    assertThat(status.get("accepted").asBoolean()).isTrue();
    assertThat(status.get("acceptedAt").isNull()).isFalse();
  }

  @Test
  void registeringWithoutAgreeingIsAFieldError() {
    var response =
        new ApiClient(port)
            .post(
                ApiPaths.AUTH_REGISTER,
                Map.of(
                    "email",
                    newEmail(),
                    "password",
                    PASSWORD,
                    "displayName",
                    "No Terms",
                    "acceptTerms",
                    false));
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().get("errors").has("acceptTerms")).isTrue();
  }

  @Test
  void aNewVersionAsksAgainAndCanBeAgreedTo() {
    String email = newEmail();
    ApiClient client = register(email);
    // As if the terms changed after registration: the agreement is to an earlier version.
    jdbc.sql(
            "UPDATE terms_acceptances SET version = '2000-01-01'"
                + " WHERE user_id = (SELECT id FROM users WHERE email = ?)")
        .param(email)
        .update();
    assertThat(client.get(ApiPaths.ACCOUNT_TERMS).json().get("accepted").asBoolean()).isFalse();

    var response = client.post(ApiPaths.ACCOUNT_TERMS, Map.of("version", currentVersion));
    assertThat(response.status()).isEqualTo(204);
    assertThat(client.get(ApiPaths.ACCOUNT_TERMS).json().get("accepted").asBoolean()).isTrue();
    // The earlier agreement stays on record.
    assertThat(
            jdbc.sql(
                    "SELECT count(*) FROM terms_acceptances"
                        + " WHERE user_id = (SELECT id FROM users WHERE email = ?)")
                .param(email)
                .query(Long.class)
                .single())
        .isEqualTo(2L);
  }

  @Test
  void agreeingToAVersionThatIsNoLongerCurrentConflicts() {
    ApiClient client = register(newEmail());
    var response = client.post(ApiPaths.ACCOUNT_TERMS, Map.of("version", "2000-01-01"));
    assertThat(response.status()).isEqualTo(409);
  }

  @Test
  void theDemoUsersHaveAgreed() {
    ApiClient client = new ApiClient(port);
    client.login("user@example.com", "user-password");
    assertThat(client.get(ApiPaths.ACCOUNT_TERMS).json().get("accepted").asBoolean()).isTrue();
  }

  @Test
  void itNeedsALogin() {
    assertThat(new ApiClient(port).get(ApiPaths.ACCOUNT_TERMS).status()).isEqualTo(401);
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
                "Terms Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String newEmail() {
    return "terms-" + UUID.randomUUID() + "@example.com";
  }
}

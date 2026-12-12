package com.example.app.integration.exchangerate;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.FakeExchangeRates;
import com.example.app.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

/** Against a local stand-in for the rate API (FakeExchangeRates). */
@IntegrationTest
class ExchangeRateIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Autowired FakeExchangeRates api;
  @Autowired ExchangeRateService service;

  @BeforeEach
  void startFresh() {
    api.reset();
    service.clear();
  }

  @Test
  void ratesComeFromTheApiAndAreReused() {
    ApiClient client = loggedIn();

    JsonNode rates = client.get(ApiPaths.EXCHANGE_RATES).json();
    assertThat(rates.get("base").asString()).isEqualTo("JPY");
    assertThat(rates.get("date").asString()).isEqualTo("2026-12-11");
    assertThat(rates.get("rates").get("USD").decimalValue()).isEqualByComparingTo("0.0062");
    assertThat(api.queries()).containsExactly("base=JPY&symbols=USD,EUR");

    client.get(ApiPaths.EXCHANGE_RATES);
    assertThat(api.queries()).hasSize(1); // reused for app.exchange-rates.refresh
  }

  @Test
  void aPassingFailureIsRetried() {
    api.failNext(503, 502);
    JsonNode rates = loggedIn().get(ApiPaths.EXCHANGE_RATES).json();
    assertThat(rates.get("rates").has("USD")).isTrue();
    assertThat(api.queries()).hasSize(3); // two failures, then the rates
  }

  @Test
  void aClientErrorIsNotRetriedAndThePageGetsNoRates() {
    api.failNext(400);
    JsonNode rates = loggedIn().get(ApiPaths.EXCHANGE_RATES).json();
    assertThat(rates.get("rates").isEmpty()).isTrue();
    assertThat(rates.get("date").isNull()).isTrue();
    assertThat(api.queries()).hasSize(1);
  }

  @Test
  void whenTheApiIsDownTheLastRatesAreKept() {
    assertThat(service.current()).isPresent();
    service.markStale();
    api.failNext(503, 503, 503);

    assertThat(service.current()).isPresent(); // stale, but within max-age
    assertThat(api.queries()).hasSize(4); // the first fetch, then 3 tries
  }

  @Test
  void onlyLoggedInUsersAsk() {
    assertThat(new ApiClient(port).get(ApiPaths.EXCHANGE_RATES).status()).isEqualTo(401);
  }

  private ApiClient loggedIn() {
    ApiClient client = new ApiClient(port);
    client.login("user@example.com", "user-password");
    return client;
  }
}

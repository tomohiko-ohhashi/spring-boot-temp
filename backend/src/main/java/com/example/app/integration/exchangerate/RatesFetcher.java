package com.example.app.integration.exchangerate;

import com.example.app.integration.exchangerate.ExchangeRateApi.Rates;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * One call to the API, retried on failures that may go away: no answer in time (timeouts are {@code
 * spring.http.serviceclient.exchange-rates.*}), 5xx, and 429. Other 4xx mean our request is wrong,
 * so they fail at once. A separate bean, because {@code @Retryable} works through a proxy.
 */
@Component
class RatesFetcher {

  private final ExchangeRateApi api;

  RatesFetcher(ExchangeRateApi api) {
    this.api = api;
  }

  /** Up to 3 tries, 200 ms then 400 ms apart (plus up to 100 ms of jitter). */
  @Retryable(
      includes = {
        ResourceAccessException.class,
        HttpServerErrorException.class,
        HttpClientErrorException.TooManyRequests.class
      },
      maxRetries = 2,
      delay = 200,
      multiplier = 2,
      jitter = 100)
  Rates fetch(String symbols) {
    return api.latest(ExchangeRateService.BASE, symbols);
  }
}

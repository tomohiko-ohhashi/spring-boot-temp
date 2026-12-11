package com.example.app.integration.exchangerate;

import com.example.app.integration.exchangerate.ExchangeRateApi.Rates;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Today's rates from yen (the shop's currency) to a few others, for "about US$12" next to prices.
 *
 * <p>The pattern for calling another service from a page: keep the last good answer and reuse it
 * for {@code refresh}; when the service fails, keep showing that answer for up to {@code max-age},
 * and after that show nothing rather than an error. The rates change once a day, so the API is
 * asked about once an hour per backend instance.
 */
@Service
public class ExchangeRateService {

  /** The currency prices are kept in (see V5__create_products.sql). */
  static final String BASE = "JPY";

  static final List<String> SHOWN = List.of("USD", "EUR");

  private static final Logger log = LoggerFactory.getLogger(ExchangeRateService.class);

  private final RatesFetcher fetcher;
  private final Clock clock;
  private final Duration refresh;
  private final Duration maxAge;
  private volatile @Nullable Fetched last;

  ExchangeRateService(
      RatesFetcher fetcher,
      Clock clock,
      @Value("${app.exchange-rates.refresh}") Duration refresh,
      @Value("${app.exchange-rates.max-age}") Duration maxAge) {
    this.fetcher = fetcher;
    this.clock = clock;
    this.refresh = refresh;
    this.maxAge = maxAge;
  }

  /** The rates, or empty when none could be had for {@code max-age}. */
  public Optional<Rates> current() {
    Instant now = clock.instant();
    Fetched cached = last;
    if (cached != null && cached.at().plus(refresh).isAfter(now)) {
      return Optional.of(cached.rates());
    }
    try {
      Rates rates = fetcher.fetch(String.join(",", SHOWN));
      last = new Fetched(rates, now);
      return Optional.of(rates);
    } catch (RestClientException e) {
      log.warn("Exchange rates unavailable: {}", e.getMessage());
      if (cached != null && cached.at().plus(maxAge).isAfter(now)) {
        return Optional.of(cached.rates()); // stale but recent enough
      }
      return Optional.empty();
    }
  }

  /** Forgets the last answer (tests). */
  void clear() {
    last = null;
  }

  /** Makes the last answer due for a refresh, but still usable as a fallback (tests). */
  void markStale() {
    Fetched cached = last;
    if (cached != null) {
      last = new Fetched(cached.rates(), clock.instant().minus(refresh).minusSeconds(1));
    }
  }

  private record Fetched(Rates rates, Instant at) {}
}

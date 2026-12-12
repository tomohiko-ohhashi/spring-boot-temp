package com.example.app.integration.exchangerate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * <a href="https://frankfurter.dev">Frankfurter</a>: the European Central Bank's reference rates,
 * free and without a key. Spring turns this interface into a client ({@code ExchangeRateConfig});
 * the base URL and timeouts are under {@code spring.http.serviceclient.exchange-rates.*}.
 */
@HttpExchange(accept = "application/json")
public interface ExchangeRateApi {

  /** The latest working day's rates: 1 {@code base} = rates[x] of currency x. */
  @GetExchange("/latest")
  Rates latest(@RequestParam("base") String base, @RequestParam("symbols") String symbols);

  /** The API's answer; fields it adds later are ignored. */
  record Rates(String base, LocalDate date, Map<String, BigDecimal> rates) {}
}

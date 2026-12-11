package com.example.app.integration.exchangerate;

import com.example.app.common.ApiPaths;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "exchange-rates")
public class ExchangeRateController {

  private final ExchangeRateService service;

  ExchangeRateController(ExchangeRateService service) {
    this.service = service;
  }

  /**
   * Rates from the shop's currency.
   *
   * @param date the working day they are from; null (and no rates) when unavailable
   * @param rates 1 {@code base} = rates[x] of currency x
   */
  public record ExchangeRatesResponse(
      String base,
      @Schema(
              types = {"string", "null"},
              format = "date")
          @Nullable LocalDate date,
      Map<String, BigDecimal> rates) {}

  @Operation(
      summary = "Rates from the shop's currency to a few others (ECB reference rates)",
      description = "Empty rates when the rate service cannot be reached; prices then show alone.")
  @GetMapping(ApiPaths.EXCHANGE_RATES)
  public ExchangeRatesResponse exchangeRates() {
    return service
        .current()
        .map(rates -> new ExchangeRatesResponse(rates.base(), rates.date(), rates.rates()))
        .orElseGet(() -> new ExchangeRatesResponse(ExchangeRateService.BASE, null, Map.of()));
  }
}

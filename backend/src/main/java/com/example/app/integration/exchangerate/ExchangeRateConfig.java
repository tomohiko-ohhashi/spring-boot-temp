package com.example.app.integration.exchangerate;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

/** Makes {@link ExchangeRateApi} a bean, in the HTTP service group {@code exchange-rates}. */
@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = "exchange-rates", types = ExchangeRateApi.class)
class ExchangeRateConfig {}

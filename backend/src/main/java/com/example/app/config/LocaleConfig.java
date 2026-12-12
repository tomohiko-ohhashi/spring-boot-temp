package com.example.app.config;

import com.example.app.common.Languages;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/**
 * The language of a request is its Accept-Language, narrowed to {@link Languages#SUPPORTED}. The
 * frontend sends the page's language, which follows the user's choice ({@code users.locale}). The
 * same language is used for bean validation messages, so they never come out in a third one.
 */
@Configuration(proxyBeanMethods = false)
class LocaleConfig {

  @Bean
  LocaleResolver localeResolver() {
    AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
    resolver.setSupportedLocales(Languages.SUPPORTED.stream().map(Locale::forLanguageTag).toList());
    resolver.setDefaultLocale(Locale.forLanguageTag(Languages.DEFAULT));
    return resolver;
  }
}

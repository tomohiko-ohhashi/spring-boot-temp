package com.example.app.support;

import com.example.app.common.Messages;
import org.springframework.context.support.ResourceBundleMessageSource;

/** {@link Messages} without Spring, set up like spring.messages in application.yaml. */
public final class TestMessages {

  private TestMessages() {}

  public static Messages create() {
    ResourceBundleMessageSource source = new ResourceBundleMessageSource();
    source.setBasename("messages");
    source.setDefaultEncoding("UTF-8");
    source.setFallbackToSystemLocale(false);
    source.setAlwaysUseMessageFormat(true);
    return new Messages(source);
  }
}

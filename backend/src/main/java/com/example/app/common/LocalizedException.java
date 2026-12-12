package com.example.app.common;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSourceResolvable;

/**
 * An exception whose text for the user is a key in {@code messages.properties}, so the response is
 * in the user's language. {@link #getMessage()} is the key, for logs.
 */
public abstract class LocalizedException extends RuntimeException
    implements MessageSourceResolvable {

  private final String code;
  private final List<Object> arguments;

  protected LocalizedException(String code, Object... arguments) {
    super(code);
    this.code = code;
    this.arguments = List.of(arguments);
  }

  @Override
  public String[] getCodes() {
    return new String[] {code};
  }

  @Override
  public Object[] getArguments() {
    return arguments.toArray();
  }

  @Override
  public @Nullable String getDefaultMessage() {
    return null;
  }
}

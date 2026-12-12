package com.example.app.common;

/** Thrown when a resource does not exist or is not visible to the current user. */
public class NotFoundException extends LocalizedException {

  /**
   * @param code the key in {@code messages.properties}
   */
  public NotFoundException(String code, Object... arguments) {
    super(code, arguments);
  }
}

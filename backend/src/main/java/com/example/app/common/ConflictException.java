package com.example.app.common;

/** Thrown when a request conflicts with the current state of a resource. */
public class ConflictException extends LocalizedException {

  /**
   * @param code the key in {@code messages.properties}
   */
  public ConflictException(String code, Object... arguments) {
    super(code, arguments);
  }
}

package com.example.app.common;

/** A signed request (a webhook) whose signature does not check out. Answered with 401. */
public class InvalidSignatureException extends LocalizedException {

  /**
   * @param code the key in {@code messages.properties}
   */
  public InvalidSignatureException(String code, Object... arguments) {
    super(code, arguments);
  }
}

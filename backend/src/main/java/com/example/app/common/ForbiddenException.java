package com.example.app.common;

/**
 * Not allowed right now, for a reason the user should read (sign-up is closed). Answered with 403
 * {@code forbidden} and the message. Missing permissions are Spring Security's job, not this.
 */
public class ForbiddenException extends LocalizedException {

  /**
   * @param code the key in {@code messages.properties}
   */
  public ForbiddenException(String code, Object... arguments) {
    super(code, arguments);
  }
}

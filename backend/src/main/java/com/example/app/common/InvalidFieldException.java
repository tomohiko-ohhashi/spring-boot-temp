package com.example.app.common;

/**
 * One request field is wrong in a way only the service can tell (a wrong current password, an
 * address that is already the user's). Answered like a failed {@code @Valid}: 400 {@code
 * validation-failed} with {@code errors: {field: message}}, so forms show it under the field.
 */
public class InvalidFieldException extends RuntimeException {

  private final String field;

  public InvalidFieldException(String field, String message) {
    super(message);
    this.field = field;
  }

  public String field() {
    return field;
  }
}

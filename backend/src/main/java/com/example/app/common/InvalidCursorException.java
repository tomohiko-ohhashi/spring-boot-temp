package com.example.app.common;

/** Thrown when a paging cursor cannot be decoded. */
public class InvalidCursorException extends RuntimeException {

  public InvalidCursorException() {
    super("The cursor is not valid. Pass back the nextCursor value the API returned.");
  }
}

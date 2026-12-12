package com.example.app.common;

/** Thrown when a paging cursor cannot be decoded. */
public class InvalidCursorException extends LocalizedException {

  public InvalidCursorException() {
    super("error.invalidCursor");
  }
}

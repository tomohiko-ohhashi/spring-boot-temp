package com.example.app.common;

/** Thrown when the same action is repeated sooner than allowed. */
public class TooManyRequestsException extends RuntimeException {

  public TooManyRequestsException(String message) {
    super(message);
  }
}

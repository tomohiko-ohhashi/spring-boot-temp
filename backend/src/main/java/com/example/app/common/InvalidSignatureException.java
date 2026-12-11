package com.example.app.common;

/** A signed request (a webhook) whose signature does not check out. Answered with 401. */
public class InvalidSignatureException extends RuntimeException {

  public InvalidSignatureException(String message) {
    super(message);
  }
}

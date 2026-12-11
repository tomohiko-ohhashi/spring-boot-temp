package com.example.app.common;

/** Thrown when a one-time link from an email is unknown, already used or expired. */
public class InvalidLinkException extends RuntimeException {

  public InvalidLinkException() {
    super("This link is invalid or has expired.");
  }
}

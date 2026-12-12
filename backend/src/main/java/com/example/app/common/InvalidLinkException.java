package com.example.app.common;

/** Thrown when a one-time link from an email is unknown, already used or expired. */
public class InvalidLinkException extends LocalizedException {

  public InvalidLinkException() {
    super("error.invalidLink");
  }
}

package com.example.app.common;

/** Thrown when a request conflicts with the current state of a resource. */
public class ConflictException extends RuntimeException {

  public ConflictException(String message) {
    super(message);
  }
}

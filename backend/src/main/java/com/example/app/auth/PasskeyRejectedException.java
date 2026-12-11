package com.example.app.auth;

/** A passkey login did not check out, or its user cannot log in. */
class PasskeyRejectedException extends RuntimeException {

  PasskeyRejectedException(Throwable cause) {
    super("This passkey cannot be used to log in.", cause);
  }
}

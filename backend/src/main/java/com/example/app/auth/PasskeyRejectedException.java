package com.example.app.auth;

import com.example.app.common.LocalizedException;

/** A passkey login did not check out, or its user cannot log in. */
class PasskeyRejectedException extends LocalizedException {

  PasskeyRejectedException(Throwable cause) {
    super("error.passkey.rejected");
    initCause(cause);
  }
}

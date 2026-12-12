package com.example.app.auth;

import com.example.app.common.LocalizedException;

/** The password was right, and the account also needs a code from the authenticator app. */
class MfaRequiredException extends LocalizedException {

  MfaRequiredException() {
    super("error.mfa.required");
  }
}

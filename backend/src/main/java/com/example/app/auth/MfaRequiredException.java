package com.example.app.auth;

/** The password was right, and the account also needs a code from the authenticator app. */
class MfaRequiredException extends RuntimeException {

  MfaRequiredException() {
    super("Enter the code from your authenticator app.");
  }
}

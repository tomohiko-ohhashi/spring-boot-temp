package com.example.app.auth;

import java.io.Serial;
import java.util.Locale;

/**
 * A social login that cannot go ahead. It happens while the browser is being sent back from the
 * provider, so it becomes {@code ?socialError=<reason>} on the login or account page rather than a
 * JSON problem; the frontend has the words for each reason.
 */
final class SocialLoginException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  enum Reason {
    /** The provider said no, or the user cancelled there. */
    FAILED,
    /** The provider gave no verified email address, which a new account needs. */
    NO_EMAIL,
    /** A user already has that address: they log in as usual and link it from Account. */
    EMAIL_TAKEN,
    SIGN_UP_CLOSED,
    /** An admin disabled the account. */
    DISABLED,
    /** That account at the provider is linked to another user. */
    IN_USE,
    /** The user already linked another account at the same provider. */
    ALREADY_LINKED;

    /** As it appears in the URL: {@code email-taken}. */
    String code() {
      return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
  }

  private final Reason reason;

  SocialLoginException(Reason reason) {
    super(reason.code());
    this.reason = reason;
  }

  Reason reason() {
    return reason;
  }
}

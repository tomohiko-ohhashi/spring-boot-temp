package com.example.app.common;

import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * Every error response is an RFC 9457 problem ({@code application/problem+json}) whose {@code type}
 * is {@code urn:problem-type:<name>}. Clients switch on the type, never on the human-readable
 * {@code detail}. The names are listed here, so the whole vocabulary is in one place.
 */
public final class Problems {

  public static final String TYPE_PREFIX = "urn:problem-type:";

  /** Request body or parameters failed validation; {@code errors} maps each field to a reason. */
  public static final String VALIDATION_FAILED = "validation-failed";

  /** No valid session: log in first. */
  public static final String UNAUTHENTICATED = "unauthenticated";

  /** Wrong email or password (the same for both, so accounts cannot be probed). */
  public static final String INVALID_CREDENTIALS = "invalid-credentials";

  /**
   * The email and password were right, and the account has two-factor authentication on: send the
   * login again with {@code code}.
   */
  public static final String MFA_REQUIRED = "mfa-required";

  /** Logged in, but not allowed to do this. */
  public static final String FORBIDDEN = "forbidden";

  /** The X-XSRF-TOKEN header is missing or does not match the XSRF-TOKEN cookie. */
  public static final String CSRF_TOKEN_INVALID = "csrf-token-invalid";

  /** The resource does not exist, or belongs to someone else. */
  public static final String NOT_FOUND = "not-found";

  /** The request conflicts with the current state (duplicate, stale version). */
  public static final String CONFLICT = "conflict";

  /** A one-time link from an email is unknown, used or expired. */
  public static final String INVALID_LINK = "invalid-link";

  /** A paging cursor is malformed (it is opaque: pass back what the API returned). */
  public static final String INVALID_CURSOR = "invalid-cursor";

  /** A webhook's signature is missing, wrong or too old (Standard Webhooks headers). */
  public static final String INVALID_SIGNATURE = "invalid-signature";

  /** Slow down: too many attempts or requests. */
  public static final String TOO_MANY_REQUESTS = "too-many-requests";

  /** Something failed on the server. Details are only in the server log. */
  public static final String INTERNAL_ERROR = "internal-error";

  private Problems() {}

  public static ProblemDetail of(HttpStatusCode status, String type, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(URI.create(TYPE_PREFIX + type));
    return problem;
  }

  /**
   * A type for problems Spring raises itself (405, 415, ...): the status name, e.g. {@code
   * method-not-allowed}.
   */
  public static String typeForStatus(HttpStatusCode status) {
    HttpStatus known = HttpStatus.resolve(status.value());
    return known == null
        ? "http-" + status.value()
        : known.name().toLowerCase(Locale.ROOT).replace('_', '-');
  }
}

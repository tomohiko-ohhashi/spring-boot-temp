package com.example.app.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.Serial;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What a social login keeps in the session while the browser is away at the provider, and after,
 * while two-factor authentication waits for a code. Each is used once and expires.
 */
final class SocialSession {

  /** How long the browser may stay at the provider, and how long a code may take after. */
  static final Duration LIFETIME = Duration.ofMinutes(10);

  private static final String NEXT = SocialSession.class.getName() + ".next";
  private static final String LINK = SocialSession.class.getName() + ".link";
  private static final String PENDING = SocialSession.class.getName() + ".pending";

  private SocialSession() {}

  /** A logged-in user asked to link a provider (POST, so another site cannot start it). */
  record Link(UUID userId, String provider, Instant expiresAt) implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
  }

  /** The provider vouched for the user, who has two-factor authentication on: a code is next. */
  record Pending(UUID userId, String provider, String next, Instant expiresAt)
      implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
  }

  /**
   * Where to go after logging in: a path on this site, from {@code ?next=} on the start address.
   * Anything else (another site, {@code //host}) is dropped.
   */
  static void rememberNext(HttpServletRequest request) {
    String next = request.getParameter("next");
    HttpSession session = request.getSession();
    if (next != null && next.startsWith("/") && !next.startsWith("//") && !next.contains("\\")) {
      session.setAttribute(NEXT, next);
    } else {
      session.removeAttribute(NEXT);
    }
  }

  static String takeNext(HttpSession session) {
    Object next = session.getAttribute(NEXT);
    session.removeAttribute(NEXT);
    return next instanceof String path ? path : "/";
  }

  static void startLink(HttpSession session, UUID userId, SocialProvider provider, Instant now) {
    session.setAttribute(LINK, new Link(userId, provider.id(), now.plus(LIFETIME)));
  }

  /** The link request for this provider, if one is open; it is used up either way. */
  static @Nullable Link takeLink(HttpSession session, String provider, Instant now) {
    Object value = session.getAttribute(LINK);
    session.removeAttribute(LINK);
    return value instanceof Link link
            && link.provider().equals(provider)
            && now.isBefore(link.expiresAt())
        ? link
        : null;
  }

  static void setPending(HttpSession session, Pending pending) {
    session.setAttribute(PENDING, pending);
  }

  static @Nullable Pending pending(HttpSession session, Instant now) {
    return session.getAttribute(PENDING) instanceof Pending pending
            && now.isBefore(pending.expiresAt())
        ? pending
        : null;
  }

  static void clearPending(HttpSession session) {
    session.removeAttribute(PENDING);
  }

  /** Forgets every unfinished social login, e.g. when someone logs in. */
  static void clear(HttpSession session) {
    session.removeAttribute(LINK);
    session.removeAttribute(PENDING);
    session.removeAttribute(NEXT);
  }
}

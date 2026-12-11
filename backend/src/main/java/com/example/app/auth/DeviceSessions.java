package com.example.app.auth;

import com.example.app.common.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

/**
 * The devices a user is logged in on, one per session.
 *
 * <p>Spring Session indexes sessions by the login name (the email address), which is how all of a
 * user's sessions are found. The session id is the cookie value, so it never leaves the server: the
 * API names a session by a hash of its id instead.
 */
@Service
public class DeviceSessions {

  private static final String USER_AGENT = "app.userAgent";
  private static final String IP_ADDRESS = "app.ipAddress";
  private static final int MAX_USER_AGENT = 300;

  private final FindByIndexNameSessionRepository<? extends Session> sessions;
  private final ApplicationEventPublisher events;

  DeviceSessions(
      FindByIndexNameSessionRepository<? extends Session> sessions,
      ApplicationEventPublisher events) {
    this.sessions = sessions;
    this.events = events;
  }

  /** Remembers where a login came from, to show it in the list later. */
  static void describe(HttpSession session, HttpServletRequest request) {
    String userAgent = request.getHeader("User-Agent");
    if (userAgent != null) {
      session.setAttribute(
          USER_AGENT, userAgent.substring(0, Math.min(userAgent.length(), MAX_USER_AGENT)));
    }
    session.setAttribute(IP_ADDRESS, request.getRemoteAddr());
  }

  /** Newest activity first; the current session is marked. */
  public List<AccountDtos.SessionResponse> list(String email, @Nullable String currentSessionId) {
    return sessions.findByPrincipalName(email).values().stream()
        .map(session ->
            new AccountDtos.SessionResponse(
                handle(session.getId()),
                session.getId().equals(currentSessionId),
                session.getCreationTime(),
                session.getLastAccessedTime(),
                session.getAttribute(USER_AGENT),
                session.getAttribute(IP_ADDRESS)))
        .sorted(Comparator.comparing(AccountDtos.SessionResponse::lastActiveAt).reversed())
        .toList();
  }

  /** Ends one of the user's sessions. Use logout to end the current one. */
  void end(String email, String handle, @Nullable String currentSessionId) {
    String id =
        sessions.findByPrincipalName(email).keySet().stream()
            .filter(sessionId -> handle(sessionId).equals(handle))
            .findFirst()
            .orElseThrow(() -> new NotFoundException("Session not found."));
    if (id.equals(currentSessionId)) {
      throw new NotFoundException("Use log out to end the current session.");
    }
    sessions.deleteById(id);
    events.publishEvent(new SessionsEndedEvent(List.of(handle(id))));
  }

  /** Ends every session of the user except {@code keep} (null: every session). */
  public void endAllExcept(String email, @Nullable String keep) {
    Map<String, ? extends Session> all = sessions.findByPrincipalName(email);
    List<String> ended = all.keySet().stream().filter(id -> !id.equals(keep)).toList();
    ended.forEach(sessions::deleteById);
    events.publishEvent(
        new SessionsEndedEvent(ended.stream().map(DeviceSessions::handle).toList()));
  }

  /** How the API names a session: a hash of its id (the id itself is the cookie, a secret). */
  public static String handle(String sessionId) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(sessionId.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest, 0, 16);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is always available", e);
    }
  }
}

package com.example.app.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;

/** Logs the browser in: every way to log in ends here. */
@Component
class SessionStarter {

  private final SessionAuthenticationStrategy sessionStrategy;
  private final SecurityContextRepository contextRepository =
      new HttpSessionSecurityContextRepository();
  private final SecurityContextHolderStrategy contextHolder =
      SecurityContextHolder.getContextHolderStrategy();

  SessionStarter(SessionAuthenticationStrategy sessionStrategy) {
    this.sessionStrategy = sessionStrategy;
  }

  /** A new session id and CSRF token, with the user stored in the session. */
  void start(AppUserPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
    var authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            principal, null, principal.getAuthorities());
    sessionStrategy.onAuthentication(authentication, request, response);
    SecurityContext context = contextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    contextHolder.setContext(context);
    contextRepository.saveContext(context, request, response);
    DeviceSessions.describe(request.getSession(), request);
    // A social login someone else started in this browser must not finish as this user.
    SocialSession.clear(request.getSession());
    // The CSRF token was rotated; touch the new one so this response already sets the cookie.
    if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken csrfToken) {
      csrfToken.getToken();
    }
  }
}

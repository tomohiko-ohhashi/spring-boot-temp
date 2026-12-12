package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ApiPaths;
import com.example.app.user.RolePermissions;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.client.OAuth2LoginConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Social login with Spring Security's OAuth 2.0 client ({@code oauth2Login}), adapted to a JSON API
 * behind a single-page app:
 *
 * <ol>
 *   <li>The login page links to {@code /api/auth/social/start/{provider}?next=/notes}; Spring sends
 *       the browser to the provider with a {@code state} kept in the session.
 *   <li>The provider sends it back to {@code /api/auth/social/callback/{provider}}; Spring checks
 *       the state, swaps the code for tokens and reads who it is.
 *   <li>{@link #onAuthenticationSuccess} decides the user ({@link SocialLoginService}) and logs in
 *       the same way as a password login, then sends the browser to the page it came for. With
 *       two-factor authentication on, it goes to the login page for a code first ({@code POST
 *       /api/auth/social/code}).
 * </ol>
 *
 * <p>The provider's tokens are not kept: the app only needs to know who logged in.
 */
@Component
public class SocialLogin {

  private static final Logger log = LoggerFactory.getLogger(SocialLogin.class);

  private final SocialClients clients;
  private final SocialLoginService service;
  private final GitHubUserService gitHubUsers;
  private final MfaService mfa;
  private final SessionStarter sessions;
  private final UserMapper users;
  private final RolePermissions rolePermissions;
  private final AuditLog audit;
  private final Clock clock;

  SocialLogin(
      SocialClients clients,
      SocialLoginService service,
      GitHubUserService gitHubUsers,
      MfaService mfa,
      SessionStarter sessions,
      UserMapper users,
      RolePermissions rolePermissions,
      AuditLog audit,
      Clock clock) {
    this.clients = clients;
    this.service = service;
    this.gitHubUsers = gitHubUsers;
    this.mfa = mfa;
    this.sessions = sessions;
    this.users = users;
    this.rolePermissions = rolePermissions;
    this.audit = audit;
    this.clock = clock;
  }

  /** For {@code http.oauth2Login(...)}. */
  public void configure(OAuth2LoginConfigurer<HttpSecurity> login) {
    login
        // The frontend's page; stops Spring from generating one.
        .loginPage("/login")
        .clientRegistrationRepository(clients)
        .authorizationEndpoint(endpoint ->
            endpoint
                .baseUri(ApiPaths.AUTH_SOCIAL_START)
                .authorizationRequestResolver(authorizationRequests()))
        .redirectionEndpoint(endpoint -> endpoint.baseUri(ApiPaths.AUTH_SOCIAL_CALLBACK + "/*"))
        .userInfoEndpoint(endpoint -> endpoint.userService(gitHubUsers))
        .authorizedClientRepository(new NoAuthorizedClients())
        .successHandler(this::onAuthenticationSuccess)
        .failureHandler(this::onAuthenticationFailure)
        // The provider's login is not ours to keep: onAuthenticationSuccess starts the real
        // session, or leaves the one there was (linking, or a login that cannot go ahead). Set
        // here because the configurer would put the session's repository on the filter.
        .withObjectPostProcessor(
            new ObjectPostProcessor<OAuth2LoginAuthenticationFilter>() {
              @Override
              public <O extends OAuth2LoginAuthenticationFilter> O postProcess(O filter) {
                filter.setSecurityContextRepository(
                    new RequestAttributeSecurityContextRepository());
                return filter;
              }
            });
  }

  private OAuth2AuthorizationRequestResolver authorizationRequests() {
    var resolver =
        new DefaultOAuth2AuthorizationRequestResolver(clients, ApiPaths.AUTH_SOCIAL_START);
    return new OAuth2AuthorizationRequestResolver() {
      @Override
      public @Nullable OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        // A provider that is off (or unreachable) is not found, rather than a server error.
        if (request.getRequestURI().startsWith(ApiPaths.AUTH_SOCIAL_START + "/")
            && clients.findByRegistrationId(providerOf(request)) == null) {
          return null;
        }
        OAuth2AuthorizationRequest authorization = resolver.resolve(request);
        if (authorization != null) {
          SocialSession.rememberNext(request);
        }
        return authorization;
      }

      @Override
      public @Nullable OAuth2AuthorizationRequest resolve(
          HttpServletRequest request, String clientRegistrationId) {
        return resolver.resolve(request, clientRegistrationId);
      }
    };
  }

  private void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    if (!(authentication instanceof OAuth2AuthenticationToken token)) {
      throw new IllegalStateException("Unexpected authentication");
    }
    SocialProfile profile = SocialProfile.from(token);
    HttpSession session = request.getSession();
    Instant now = clock.instant();
    String next = SocialSession.takeNext(session);
    SocialSession.Link link = SocialSession.takeLink(session, profile.provider().id(), now);
    if (link != null && link.userId().equals(loggedInUserId(request))) {
      try {
        service.link(link.userId(), profile);
        redirect(response, "/account?social=linked");
      } catch (SocialLoginException e) {
        redirect(response, "/account?socialError=" + e.reason().code());
      }
      return;
    }
    User user;
    try {
      user = service.logIn(profile);
    } catch (SocialLoginException e) {
      failed(profile.email(), e.reason());
      redirect(response, "/login?socialError=" + e.reason().code());
      return;
    }
    if (mfa.isEnabled(user.id())) {
      SocialSession.setPending(
          session,
          new SocialSession.Pending(
              user.id(), profile.provider().id(), next, now.plus(SocialSession.LIFETIME)));
      redirect(
          response,
          UriComponentsBuilder.fromPath("/login")
              .queryParam("step", "code")
              .queryParam("next", next)
              .build()
              .toUriString());
      return;
    }
    sessions.start(AppUserPrincipal.of(user, rolePermissions.of(user.role())), request, response);
    users.recordLogin(user.id(), clock.instant());
    audit
        .event(AuditAction.LOGIN)
        .actor(user.id(), user.email())
        .detail("method", profile.provider().id())
        .record();
    redirect(response, next);
  }

  private void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    // Cancelled at the provider, an old or replayed callback, the provider is down...
    log.info("Social login failed: {}", exception.getMessage());
    HttpSession session = request.getSession(false);
    boolean linking =
        session != null
            && SocialSession.takeLink(session, providerOf(request), clock.instant()) != null;
    String reason = SocialLoginException.Reason.FAILED.code();
    if (linking) {
      redirect(response, "/account?socialError=" + reason);
    } else {
      failed(null, SocialLoginException.Reason.FAILED);
      redirect(response, "/login?socialError=" + reason);
    }
  }

  private void failed(@Nullable String email, SocialLoginException.Reason reason) {
    audit
        .event(AuditAction.LOGIN_FAILED)
        .actor(null, email)
        .detail("reason", "social-" + reason.code())
        .record();
  }

  /** Who is logged in in this browser: the session still has it, as this login is not stored. */
  private static @Nullable UUID loggedInUserId(HttpServletRequest request) {
    Authentication current =
        new HttpSessionSecurityContextRepository()
            .loadDeferredContext(request)
            .get()
            .getAuthentication();
    return current != null && current.getPrincipal() instanceof AppUserPrincipal user
        ? user.id()
        : null;
  }

  private static String providerOf(HttpServletRequest request) {
    String path = request.getRequestURI();
    return path.substring(path.lastIndexOf('/') + 1);
  }

  /** To a page of the frontend, on the address the browser is using. */
  private static void redirect(HttpServletResponse response, String path) throws IOException {
    response.sendRedirect(path);
  }

  /** Nothing to keep: the provider's access token is not used after login. */
  private static final class NoAuthorizedClients implements OAuth2AuthorizedClientRepository {

    @Override
    public <T extends OAuth2AuthorizedClient> @Nullable T loadAuthorizedClient(
        String clientRegistrationId, Authentication principal, HttpServletRequest request) {
      return null;
    }

    @Override
    public void saveAuthorizedClient(
        OAuth2AuthorizedClient authorizedClient,
        Authentication principal,
        HttpServletRequest request,
        HttpServletResponse response) {}

    @Override
    public void removeAuthorizedClient(
        String clientRegistrationId,
        Authentication principal,
        HttpServletRequest request,
        HttpServletResponse response) {}
  }
}

package com.example.app.auth;

import com.example.app.common.ApiPaths;
import com.example.app.common.Problems;
import com.example.app.user.RolePermissions;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import com.example.app.user.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Clock;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * JSON login for the SPA. Logout is handled by Spring Security at {@code POST /api/auth/logout}.
 */
@RestController
@Tag(name = "auth")
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final SessionAuthenticationStrategy sessionStrategy;
  private final RegistrationService registrationService;
  private final EmailVerificationService emailVerification;
  private final LoginThrottle loginThrottle;
  private final UserMapper users;
  private final Clock clock;
  private final RolePermissions rolePermissions;
  private final SecurityContextRepository contextRepository =
      new HttpSessionSecurityContextRepository();
  private final SecurityContextHolderStrategy contextHolder =
      SecurityContextHolder.getContextHolderStrategy();

  AuthController(
      AuthenticationManager authenticationManager,
      SessionAuthenticationStrategy sessionStrategy,
      RegistrationService registrationService,
      EmailVerificationService emailVerification,
      LoginThrottle loginThrottle,
      UserMapper users,
      RolePermissions rolePermissions,
      Clock clock) {
    this.authenticationManager = authenticationManager;
    this.sessionStrategy = sessionStrategy;
    this.registrationService = registrationService;
    this.emailVerification = emailVerification;
    this.loginThrottle = loginThrottle;
    this.users = users;
    this.rolePermissions = rolePermissions;
    this.clock = clock;
  }

  @Operation(summary = "Issue a CSRF token (also set as the XSRF-TOKEN cookie)")
  @GetMapping(ApiPaths.AUTH_CSRF)
  public AuthDtos.CsrfResponse csrf(@Parameter(hidden = true) CsrfToken token) {
    return new AuthDtos.CsrfResponse(token.getHeaderName(), token.getToken());
  }

  @Operation(summary = "Log in with email and password")
  @PostMapping(ApiPaths.AUTH_LOGIN)
  public UserResponse login(
      @Valid @RequestBody AuthDtos.LoginRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    String email = body.email().trim();
    String clientIp = request.getRemoteAddr();
    if (loginThrottle.isLocked(email, clientIp)) {
      throw new LockedException("Too many failed attempts");
    }
    Authentication authentication;
    try {
      authentication =
          authenticationManager.authenticate(
              UsernamePasswordAuthenticationToken.unauthenticated(email, body.password()));
    } catch (AuthenticationException e) {
      loginThrottle.recordFailure(email, clientIp);
      throw e;
    }
    loginThrottle.recordSuccess(email, clientIp);
    startSession(authentication, request, response);
    if (!(authentication.getPrincipal() instanceof AppUserPrincipal principal)) {
      throw new IllegalStateException("Unexpected principal after login");
    }
    users.recordLogin(principal.id(), clock.instant());
    return currentUser(principal);
  }

  @Operation(summary = "Create an account, email a confirmation link and log in")
  @PostMapping(ApiPaths.AUTH_REGISTER)
  @ResponseStatus(HttpStatus.CREATED)
  public UserResponse register(
      @Valid @RequestBody AuthDtos.RegisterRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    emailVerification.sendLink(registrationService.register(body));
    return login(new AuthDtos.LoginRequest(body.email(), body.password()), request, response);
  }

  @Operation(summary = "The logged-in user")
  @GetMapping(ApiPaths.AUTH_ME)
  @Transactional(readOnly = true)
  public UserResponse me(@AuthenticationPrincipal AppUserPrincipal principal) {
    return currentUser(principal);
  }

  @ExceptionHandler(LockedException.class)
  ResponseEntity<ProblemDetail> handleLocked() {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .body(
            Problems.of(
                HttpStatus.TOO_MANY_REQUESTS,
                Problems.TOO_MANY_REQUESTS,
                "Too many failed attempts. Try again later."));
  }

  @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
  ResponseEntity<ProblemDetail> handleBadCredentials() {
    // Same message for unknown email and wrong password, so accounts cannot be probed.
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(
            Problems.of(
                HttpStatus.UNAUTHORIZED,
                Problems.INVALID_CREDENTIALS,
                "Invalid email or password."));
  }

  private void startSession(
      Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    sessionStrategy.onAuthentication(authentication, request, response);
    SecurityContext context = contextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    contextHolder.setContext(context);
    contextRepository.saveContext(context, request, response);
    DeviceSessions.describe(request.getSession(), request);
    // The CSRF token was rotated; touch the new one so this response already sets the cookie.
    if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken csrfToken) {
      csrfToken.getToken();
    }
  }

  private UserResponse currentUser(AppUserPrincipal principal) {
    User user =
        users
            .findById(principal.id())
            .orElseThrow(() -> new BadCredentialsException("User no longer exists"));
    return UserResponse.from(user, rolePermissions.of(user.role()));
  }
}

package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ApiPaths;
import com.example.app.common.InvalidFieldException;
import com.example.app.common.Messages;
import com.example.app.common.Problems;
import com.example.app.ratelimit.RateLimit;
import com.example.app.user.RolePermissions;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import com.example.app.user.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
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
  private final SessionStarter sessions;
  private final RegistrationService registrationService;
  private final EmailVerificationService emailVerification;
  private final LoginThrottle loginThrottle;
  private final MfaService mfa;
  private final PasskeyService passkeys;
  private final UserDetailsService userDetailsService;
  private final UserMapper users;
  private final Clock clock;
  private final RolePermissions rolePermissions;
  private final AuditLog audit;
  private final Messages messages;

  AuthController(
      AuthenticationManager authenticationManager,
      SessionStarter sessions,
      RegistrationService registrationService,
      EmailVerificationService emailVerification,
      LoginThrottle loginThrottle,
      MfaService mfa,
      PasskeyService passkeys,
      UserDetailsService userDetailsService,
      UserMapper users,
      RolePermissions rolePermissions,
      AuditLog audit,
      Messages messages,
      Clock clock) {
    this.authenticationManager = authenticationManager;
    this.sessions = sessions;
    this.registrationService = registrationService;
    this.emailVerification = emailVerification;
    this.loginThrottle = loginThrottle;
    this.mfa = mfa;
    this.passkeys = passkeys;
    this.userDetailsService = userDetailsService;
    this.users = users;
    this.rolePermissions = rolePermissions;
    this.audit = audit;
    this.messages = messages;
    this.clock = clock;
  }

  @Operation(summary = "Issue a CSRF token (also set as the XSRF-TOKEN cookie)")
  @GetMapping(ApiPaths.AUTH_CSRF)
  public AuthDtos.CsrfResponse csrf(@Parameter(hidden = true) CsrfToken token) {
    return new AuthDtos.CsrfResponse(token.getHeaderName(), token.getToken());
  }

  @Operation(
      summary = "Log in with email and password",
      description =
          "With two-factor authentication on, the first try answers 401 mfa-required; send the"
              + " same request again with code. A wrong code is 400 validation-failed on code.")
  @RateLimit("sign-in")
  @PostMapping(ApiPaths.AUTH_LOGIN)
  public UserResponse login(
      @Valid @RequestBody AuthDtos.LoginRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    String email = body.email().trim();
    String clientIp = request.getRemoteAddr();
    if (loginThrottle.isLocked(email, clientIp)) {
      loginFailed(email, "too-many-attempts");
      throw new LockedException("Too many failed attempts");
    }
    Authentication authentication;
    try {
      authentication =
          authenticationManager.authenticate(
              UsernamePasswordAuthenticationToken.unauthenticated(email, body.password()));
    } catch (AuthenticationException e) {
      loginThrottle.recordFailure(email, clientIp);
      loginFailed(email, e instanceof DisabledException ? "disabled" : "wrong-password");
      throw e;
    }
    if (!(authentication.getPrincipal() instanceof AppUserPrincipal principal)) {
      throw new IllegalStateException("Unexpected principal after login");
    }
    boolean withCode = checkSecondFactor(principal, body.code(), email, clientIp);
    loginThrottle.recordSuccess(email, clientIp);
    sessions.start(principal, request, response);
    users.recordLogin(principal.id(), clock.instant());
    audit
        .event(AuditAction.LOGIN)
        .actor(principal.id(), principal.email())
        .detail("method", withCode ? "password+code" : "password")
        .record();
    return currentUser(principal);
  }

  @Operation(summary = "Create an account, email a confirmation link and log in")
  @RateLimit("sign-up")
  @PostMapping(ApiPaths.AUTH_REGISTER)
  @ResponseStatus(HttpStatus.CREATED)
  public UserResponse register(
      @Valid @RequestBody AuthDtos.RegisterRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    emailVerification.sendLink(registrationService.register(body));
    return login(new AuthDtos.LoginRequest(body.email(), body.password(), null), request, response);
  }

  @Operation(
      summary = "Start logging in with a passkey",
      description =
          "Returns the options for navigator.credentials.get()"
              + " (PublicKeyCredentialRequestOptionsJSON); then send the result to POST"
              + " /api/auth/passkey.")
  @RateLimit("sign-in")
  @PostMapping(ApiPaths.AUTH_PASSKEY_OPTIONS)
  public Map<String, Object> passkeyOptions(
      HttpServletRequest request, HttpServletResponse response) {
    return passkeys.loginOptions(request, response);
  }

  @Operation(
      summary = "Log in with a passkey",
      description =
          "No password or two-factor code: the passkey is something you have, unlocked with your"
              + " fingerprint, face or PIN. 401 invalid-credentials when it is not accepted.")
  @RateLimit("sign-in")
  @PostMapping(ApiPaths.AUTH_PASSKEY)
  public UserResponse passkeyLogin(
      @Valid @RequestBody PasskeyDtos.PasskeyLoginRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    UserDetails details;
    try {
      details =
          userDetailsService.loadUserByUsername(
              passkeys.authenticate(body.credential(), request, response));
      new AccountStatusUserDetailsChecker().check(details);
    } catch (AuthenticationException e) {
      audit
          .event(AuditAction.LOGIN_FAILED)
          .actor(null, null)
          .detail("reason", "passkey-rejected")
          .record();
      throw new PasskeyRejectedException(e);
    }
    if (!(details instanceof AppUserPrincipal principal)) {
      throw new IllegalStateException("Unexpected principal");
    }
    loginThrottle.recordSuccess(principal.email(), request.getRemoteAddr());
    audit
        .event(AuditAction.LOGIN)
        .actor(principal.id(), principal.email())
        .detail("method", "passkey")
        .record();
    sessions.start(principal, request, response);
    users.recordLogin(principal.id(), clock.instant());
    return currentUser(principal);
  }

  @Operation(
      summary = "Finish a social login with a two-factor code",
      description =
          "After a social login of an account with two-factor authentication, the browser lands on"
              + " /login?step=code. A wrong code is 400 validation-failed on code; after 10 minutes"
              + " the code field says to log in again.")
  @RateLimit("sign-in")
  @PostMapping(ApiPaths.AUTH_SOCIAL_CODE)
  public UserResponse socialCode(
      @Valid @RequestBody AuthDtos.SocialCodeRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    HttpSession session = request.getSession();
    SocialSession.Pending pending = SocialSession.pending(session, clock.instant());
    if (pending == null) {
      throw new InvalidFieldException("code", "error.social.signInAgain");
    }
    User user =
        users
            .findById(pending.userId())
            .orElseThrow(() -> new InvalidFieldException("code", "error.social.signInAgain"));
    String clientIp = request.getRemoteAddr();
    if (loginThrottle.isLocked(user.email(), clientIp)) {
      loginFailed(user.email(), "too-many-attempts");
      throw new LockedException("Too many failed attempts");
    }
    if (!mfa.verifyLogin(user.id(), body.code())) {
      loginThrottle.recordFailure(user.email(), clientIp);
      loginFailed(user.email(), "wrong-code");
      throw MfaService.wrongCode();
    }
    if (!user.enabled()) {
      SocialSession.clearPending(session);
      throw new DisabledException("Disabled");
    }
    SocialSession.clearPending(session);
    loginThrottle.recordSuccess(user.email(), clientIp);
    AppUserPrincipal principal = AppUserPrincipal.of(user, rolePermissions.of(user.role()));
    sessions.start(principal, request, response);
    users.recordLogin(user.id(), clock.instant());
    audit
        .event(AuditAction.LOGIN)
        .actor(user.id(), user.email())
        .detail("method", pending.provider() + "+code")
        .record();
    return currentUser(principal);
  }

  @ExceptionHandler(PasskeyRejectedException.class)
  ResponseEntity<ProblemDetail> handlePasskeyRejected(PasskeyRejectedException e) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Problems.of(HttpStatus.UNAUTHORIZED, Problems.INVALID_CREDENTIALS, messages.get(e)));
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
                messages.get("error.tooManyFailedAttempts")));
  }

  @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
  ResponseEntity<ProblemDetail> handleBadCredentials() {
    // Same message for unknown email and wrong password, so accounts cannot be probed.
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(
            Problems.of(
                HttpStatus.UNAUTHORIZED,
                Problems.INVALID_CREDENTIALS,
                messages.get("error.invalidCredentials")));
  }

  /**
   * With two-factor authentication on, a right password is not enough: no session starts until a
   * code is sent too. A wrong code counts as a failed login.
   */
  private boolean checkSecondFactor(
      AppUserPrincipal principal, @Nullable String code, String email, String clientIp) {
    if (!mfa.isEnabled(principal.id())) {
      return false;
    }
    if (code == null || code.isBlank()) {
      throw new MfaRequiredException();
    }
    if (!mfa.verifyLogin(principal.id(), code)) {
      loginThrottle.recordFailure(email, clientIp);
      loginFailed(email, "wrong-code");
      throw MfaService.wrongCode();
    }
    return true;
  }

  /** The email as typed: the address may not belong to anyone, which is worth seeing too. */
  private void loginFailed(String email, String reason) {
    audit.event(AuditAction.LOGIN_FAILED).actor(null, email).detail("reason", reason).record();
  }

  @ExceptionHandler(MfaRequiredException.class)
  ResponseEntity<ProblemDetail> handleMfaRequired(MfaRequiredException e) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Problems.of(HttpStatus.UNAUTHORIZED, Problems.MFA_REQUIRED, messages.get(e)));
  }

  private UserResponse currentUser(AppUserPrincipal principal) {
    User user =
        users
            .findById(principal.id())
            .orElseThrow(() -> new BadCredentialsException("User no longer exists"));
    return UserResponse.from(user, rolePermissions.of(user.role()));
  }
}

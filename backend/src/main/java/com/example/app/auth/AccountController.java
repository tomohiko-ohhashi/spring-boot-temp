package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ApiPaths;
import com.example.app.ratelimit.RateLimit;
import com.example.app.user.RolePermissions;
import com.example.app.user.User;
import com.example.app.user.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in user's own account. Admins manage other users elsewhere. */
@RestController
@Tag(name = "account")
public class AccountController {

  private final AccountService accounts;
  private final DeviceSessions deviceSessions;
  private final RolePermissions rolePermissions;
  private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();
  private final AuditLog audit;

  AccountController(
      AccountService accounts,
      DeviceSessions deviceSessions,
      RolePermissions rolePermissions,
      AuditLog audit) {
    this.accounts = accounts;
    this.deviceSessions = deviceSessions;
    this.rolePermissions = rolePermissions;
    this.audit = audit;
  }

  @Operation(summary = "Change the display name")
  @PutMapping(ApiPaths.ACCOUNT_PROFILE)
  public UserResponse updateProfile(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody AccountDtos.UpdateProfileRequest body) {
    User user = accounts.updateProfile(principal.id(), body);
    return UserResponse.from(user, rolePermissions.of(user.role()));
  }

  @Operation(
      summary = "Change the language",
      description = "The language of the app and of the emails the user gets.")
  @PutMapping(ApiPaths.ACCOUNT_LOCALE)
  public UserResponse updateLocale(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody AccountDtos.UpdateLocaleRequest body) {
    User user = accounts.updateLocale(principal.id(), body);
    return UserResponse.from(user, rolePermissions.of(user.role()));
  }

  @Operation(
      summary = "Change the password",
      description = "Needs the current password. Logs out every other device and emails the user.")
  @PutMapping(ApiPaths.ACCOUNT_PASSWORD)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody AccountDtos.ChangePasswordRequest body,
      HttpServletRequest request) {
    accounts.changePassword(principal.id(), body, request.getRemoteAddr(), sessionId(request));
  }

  @Operation(
      summary = "Start changing the email address",
      description =
          "Needs the current password. Emails a confirmation link to the new address; the old"
              + " one stays in use until the link is opened.")
  @RateLimit("email")
  @PostMapping(ApiPaths.ACCOUNT_EMAIL)
  @ResponseStatus(HttpStatus.ACCEPTED)
  public void requestEmailChange(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody AccountDtos.ChangeEmailRequest body,
      HttpServletRequest request) {
    accounts.requestEmailChange(principal.id(), body, request.getRemoteAddr());
  }

  @Operation(
      summary = "Switch to the new email address with the token from the link",
      description = "Logs the user out on every device; they log in again with the new address.")
  @PostMapping(ApiPaths.ACCOUNT_EMAIL_CONFIRM)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void confirmEmailChange(@Valid @RequestBody AccountDtos.ConfirmEmailChangeRequest body) {
    accounts.confirmEmailChange(body.token());
  }

  @Operation(
      summary = "Delete the account",
      description =
          "Needs the current password. Deletes the user's data and logs out everywhere. The last"
              + " admin gets 409.")
  @PostMapping(ApiPaths.ACCOUNT_DELETE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteAccount(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody AccountDtos.DeleteAccountRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    accounts.deleteAccount(principal.id(), body, request.getRemoteAddr());
    logoutHandler.logout(request, response, SecurityContextHolder.getContext().getAuthentication());
  }

  @Operation(summary = "Devices the user is logged in on, most recently active first")
  @GetMapping(ApiPaths.ACCOUNT_SESSIONS)
  public List<AccountDtos.SessionResponse> sessions(
      @AuthenticationPrincipal AppUserPrincipal principal, HttpServletRequest request) {
    return deviceSessions.list(principal.email(), sessionId(request));
  }

  @Operation(
      summary = "Log out another device",
      description = "404 for the current session (use log out) and for unknown ids.")
  @DeleteMapping(ApiPaths.ACCOUNT_SESSION)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void endSession(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @PathVariable String id,
      HttpServletRequest request) {
    deviceSessions.end(principal.email(), id, sessionId(request));
    audit.event(AuditAction.SESSION_ENDED).target("user", principal.id()).record();
  }

  @Operation(summary = "Log out every other device")
  @DeleteMapping(ApiPaths.ACCOUNT_SESSIONS)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void endOtherSessions(
      @AuthenticationPrincipal AppUserPrincipal principal, HttpServletRequest request) {
    deviceSessions.endAllExcept(principal.email(), sessionId(request));
    audit.event(AuditAction.OTHER_SESSIONS_ENDED).target("user", principal.id()).record();
  }

  private static @Nullable String sessionId(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    return session == null ? null : session.getId();
  }
}

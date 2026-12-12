package com.example.app.user;

import com.example.app.auth.AccountDtos.SessionResponse;
import com.example.app.auth.AppUserPrincipal;
import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import com.example.app.ratelimit.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** User management. Each endpoint names the permission it needs. */
@RestController
@Tag(name = "admin")
public class AdminUserController {

  private final RolePermissions rolePermissions;
  private final AdminUserService adminUsers;

  AdminUserController(RolePermissions rolePermissions, AdminUserService adminUsers) {
    this.rolePermissions = rolePermissions;
    this.adminUsers = adminUsers;
  }

  @Operation(summary = "Users, newest first; q matches email or name, role and enabled filter")
  @GetMapping(ApiPaths.ADMIN_USERS)
  @RequirePermission(Permission.USER_READ)
  public PageResponse<UserResponse> list(
      @ParameterObject @Valid PageQuery page, @ParameterObject @Valid UserSearch search) {
    Map<Role, Set<Permission>> grants = rolePermissions.all();
    return PageResponse.of(
            adminUsers.search(search, page.pageSize(), page.offset()),
            page,
            adminUsers.count(search))
        .map(user -> UserResponse.from(user, grants.get(user.role())));
  }

  @Operation(summary = "One user with their logged-in devices")
  @GetMapping(ApiPaths.ADMIN_USER)
  @RequirePermission(Permission.USER_READ)
  public UserDetailResponse get(@PathVariable UUID id) {
    User user = adminUsers.get(id);
    return new UserDetailResponse(
        UserResponse.from(user, rolePermissions.of(user.role())),
        adminUsers.mfaEnabled(user),
        adminUsers.sessions(user));
  }

  @Operation(
      summary = "Log a user out everywhere",
      description = "For a lost device or a suspected break-in. Not yourself.")
  @DeleteMapping(ApiPaths.ADMIN_USER_SESSIONS)
  @RequirePermission(Permission.USER_WRITE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void endSessions(
      @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
    adminUsers.endSessions(principal.id(), id);
  }

  @Operation(
      summary = "Email a user a password reset link",
      description =
          "Admins never set passwords; the user picks one through the link. 409 for a disabled"
              + " user or yourself, 429 when a link was sent a moment ago.")
  @RateLimit("email")
  @PostMapping(ApiPaths.ADMIN_USER_PASSWORD_RESET)
  @RequirePermission(Permission.USER_WRITE)
  @ResponseStatus(HttpStatus.ACCEPTED)
  public void sendPasswordReset(
      @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
    adminUsers.sendPasswordReset(principal.id(), id);
  }

  @Operation(
      summary = "Turn off a user's two-factor authentication",
      description =
          "For a user who lost their authenticator app and backup codes. Also logs them out"
              + " everywhere. 409 when it is already off, or for yourself.")
  @DeleteMapping(ApiPaths.ADMIN_USER_MFA)
  @RequirePermission(Permission.USER_WRITE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void turnOffMfa(
      @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
    adminUsers.turnOffMfa(principal.id(), id);
  }

  @Operation(summary = "Every role and what it may do")
  @GetMapping(ApiPaths.ADMIN_ROLES)
  @RequirePermission(Permission.USER_READ)
  public List<RoleResponse> roles() {
    return rolePermissions.roles();
  }

  @Operation(
      summary = "Change a user's role",
      description =
          "Not your own, and not the last admin. The user is logged out everywhere, so the new"
              + " permissions apply from their next login.")
  @PutMapping(ApiPaths.ADMIN_USER_ROLE)
  @RequirePermission(Permission.USER_WRITE)
  public UserResponse changeRole(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @PathVariable UUID id,
      @Valid @RequestBody ChangeRoleRequest body) {
    User user = adminUsers.changeRole(principal.id(), id, body.role());
    return UserResponse.from(user, rolePermissions.of(user.role()));
  }

  @Operation(
      summary = "Enable or disable a user",
      description =
          "A disabled user cannot log in and is logged out everywhere. Not yourself, and not the"
              + " last admin.")
  @PutMapping(ApiPaths.ADMIN_USER_ENABLED)
  @RequirePermission(Permission.USER_WRITE)
  public UserResponse setEnabled(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @PathVariable UUID id,
      @Valid @RequestBody SetEnabledRequest body) {
    User user = adminUsers.setEnabled(principal.id(), id, body.enabled());
    return UserResponse.from(user, rolePermissions.of(user.role()));
  }

  public record ChangeRoleRequest(@NotNull Role role) {}

  public record SetEnabledRequest(boolean enabled) {}

  /**
   * A user as admins see them.
   *
   * @param mfaEnabled whether the user logs in with two-factor authentication
   * @param sessions logged-in devices, most recently active first
   */
  public record UserDetailResponse(
      UserResponse user, boolean mfaEnabled, List<SessionResponse> sessions) {}
}

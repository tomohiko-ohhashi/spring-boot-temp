package com.example.app.user;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** User management. Each endpoint names the permission it needs. */
@RestController
@Tag(name = "admin")
public class AdminUserController {

  private final UserMapper users;
  private final RolePermissions rolePermissions;
  private final AdminUserService adminUsers;

  AdminUserController(
      UserMapper users, RolePermissions rolePermissions, AdminUserService adminUsers) {
    this.users = users;
    this.rolePermissions = rolePermissions;
    this.adminUsers = adminUsers;
  }

  @Operation(summary = "All users, newest first")
  @GetMapping(ApiPaths.ADMIN_USERS)
  @RequirePermission(Permission.USER_READ)
  @Transactional(readOnly = true)
  public PageResponse<UserResponse> list(@ParameterObject @Valid PageQuery page) {
    Map<Role, Set<Permission>> grants = rolePermissions.all();
    return PageResponse.of(users.findPage(page.pageSize(), page.offset()), page, users.count())
        .map(user -> UserResponse.from(user, grants.get(user.role())));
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
}

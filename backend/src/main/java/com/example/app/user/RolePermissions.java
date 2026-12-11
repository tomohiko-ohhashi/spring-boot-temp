package com.example.app.user;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Which role has which permission, from the {@code role_permissions} table. Read at login (the
 * session keeps the result) and when showing users, so a change takes effect at the next login.
 */
@Service
public class RolePermissions {

  private final RolePermissionMapper mapper;

  RolePermissions(RolePermissionMapper mapper) {
    this.mapper = mapper;
  }

  @Transactional(readOnly = true)
  public Set<Permission> of(Role role) {
    return all().getOrDefault(role, EnumSet.noneOf(Permission.class));
  }

  @Transactional(readOnly = true)
  public Map<Role, Set<Permission>> all() {
    Map<Role, Set<Permission>> result = new EnumMap<>(Role.class);
    for (Role role : Role.values()) {
      result.put(role, EnumSet.noneOf(Permission.class));
    }
    mapper.findAll().forEach(grant -> result.get(grant.role()).add(grant.permission()));
    return result;
  }

  /** Every role with its description and permissions, for the admin screen. */
  @Transactional(readOnly = true)
  public List<RoleResponse> roles() {
    Map<Role, Set<Permission>> grants = all();
    return mapper.findRoles().stream()
        .map(row ->
            new RoleResponse(row.name(), row.description(), List.copyOf(grants.get(row.name()))))
        .toList();
  }
}

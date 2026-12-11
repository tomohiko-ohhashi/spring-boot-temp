package com.example.app.auth;

import com.example.app.user.Role;
import com.example.app.user.User;
import java.io.Serial;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The authenticated user as stored in the HTTP session. Serializable because Spring Session JDBC
 * persists it; keep it small and free of entity references.
 */
public final class AppUserPrincipal implements UserDetails, CredentialsContainer {

  @Serial private static final long serialVersionUID = 1L;

  private final UUID id;
  private final String email;
  private final String displayName;
  private final Role role;
  private final boolean enabled;
  private final boolean locked;
  private String passwordHash;

  private AppUserPrincipal(User user, boolean locked) {
    this.id = user.id();
    this.email = user.email();
    this.displayName = user.displayName();
    this.role = user.role();
    this.enabled = user.enabled();
    this.locked = locked;
    this.passwordHash = user.passwordHash();
  }

  public static AppUserPrincipal of(User user, Instant now) {
    return new AppUserPrincipal(user, user.isLocked(now));
  }

  public UUID id() {
    return id;
  }

  public String email() {
    return email;
  }

  public String displayName() {
    return displayName;
  }

  public Role role() {
    return role;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of(new SimpleGrantedAuthority(role.authority()));
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return email;
  }

  @Override
  public boolean isAccountNonLocked() {
    return !locked;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  @Override
  public void eraseCredentials() {
    passwordHash = null;
  }
}

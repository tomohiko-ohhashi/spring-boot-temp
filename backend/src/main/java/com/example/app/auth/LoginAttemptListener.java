package com.example.app.auth;

import com.example.app.config.SecurityProperties;
import com.example.app.user.UserMapper;
import java.time.Clock;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Locks accounts after repeated bad passwords and clears the counter after a good one. */
@Component
class LoginAttemptListener {

  private final UserMapper users;
  private final SecurityProperties properties;
  private final Clock clock;

  LoginAttemptListener(UserMapper users, SecurityProperties properties, Clock clock) {
    this.users = users;
    this.properties = properties;
    this.clock = clock;
  }

  @EventListener
  @Transactional
  public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
    users.recordFailedLogin(
        event.getAuthentication().getName(),
        properties.maxFailedLogins(),
        clock.instant().plus(properties.lockDuration()));
  }

  @EventListener
  @Transactional
  public void onSuccess(AuthenticationSuccessEvent event) {
    if (event.getAuthentication().getPrincipal() instanceof AppUserPrincipal principal) {
      users.resetFailedLogins(principal.id());
    }
  }
}

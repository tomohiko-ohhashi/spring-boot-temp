package com.example.app.auth;

import com.example.app.user.UserMapper;
import java.time.Clock;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AppUserDetailsService implements UserDetailsService {

  private final UserMapper users;
  private final Clock clock;

  AppUserDetailsService(UserMapper users, Clock clock) {
    this.users = users;
    this.clock = clock;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String email) {
    return users
        .findByEmail(email)
        .map(user -> AppUserPrincipal.of(user, clock.instant()))
        .orElseThrow(() -> new UsernameNotFoundException("User not found"));
  }
}

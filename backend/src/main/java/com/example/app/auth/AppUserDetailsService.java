package com.example.app.auth;

import com.example.app.user.UserMapper;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AppUserDetailsService implements UserDetailsService {

  private final UserMapper users;

  AppUserDetailsService(UserMapper users) {
    this.users = users;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(@NonNull String email) {
    return users
        .findByEmail(email)
        .map(AppUserPrincipal::of)
        .orElseThrow(() -> new UsernameNotFoundException("User not found"));
  }
}

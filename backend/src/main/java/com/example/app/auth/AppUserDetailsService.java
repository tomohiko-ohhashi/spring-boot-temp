package com.example.app.auth;

import com.example.app.user.RolePermissions;
import com.example.app.user.UserMapper;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AppUserDetailsService implements UserDetailsService {

  private final UserMapper users;
  private final RolePermissions rolePermissions;

  AppUserDetailsService(UserMapper users, RolePermissions rolePermissions) {
    this.users = users;
    this.rolePermissions = rolePermissions;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String email) {
    return users
        .findByEmail(email)
        .map(user -> AppUserPrincipal.of(user, rolePermissions.of(user.role())))
        .orElseThrow(() -> new UsernameNotFoundException("User not found"));
  }
}

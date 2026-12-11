package com.example.app.auth;

import com.example.app.common.ConflictException;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class RegistrationService {

  private final UserMapper users;
  private final PasswordEncoder passwordEncoder;

  RegistrationService(UserMapper users, PasswordEncoder passwordEncoder) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
  }

  /** Creates the account; its email address starts unverified. */
  @Transactional
  User register(AuthDtos.RegisterRequest request) {
    String email = request.email().trim().toLowerCase(Locale.ROOT);
    if (users.existsByEmail(email)) {
      throw alreadyRegistered();
    }
    try {
      return users.insert(
          email,
          request.displayName().trim(),
          passwordEncoder.encode(request.password()),
          Role.USER);
    } catch (DuplicateKeyException e) {
      // Two sign-ups with the same email at once: the unique index decides.
      throw alreadyRegistered();
    }
  }

  private static ConflictException alreadyRegistered() {
    return new ConflictException("That email address is already registered.");
  }
}

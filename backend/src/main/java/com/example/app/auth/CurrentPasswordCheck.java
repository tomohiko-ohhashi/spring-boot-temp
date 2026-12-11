package com.example.app.auth;

import com.example.app.common.InvalidFieldException;
import com.example.app.common.NotFoundException;
import com.example.app.common.TooManyRequestsException;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Asks a logged-in user for their current password before a sensitive change, so a session left
 * open on a shared computer is not enough to take the account over. Wrong guesses count towards the
 * same lockout as failed logins.
 */
@Component
class CurrentPasswordCheck {

  /** The request field the password is sent in; errors are reported under this name. */
  static final String FIELD = "currentPassword";

  private final UserMapper users;
  private final PasswordEncoder passwordEncoder;
  private final LoginThrottle loginThrottle;

  CurrentPasswordCheck(
      UserMapper users, PasswordEncoder passwordEncoder, LoginThrottle loginThrottle) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.loginThrottle = loginThrottle;
  }

  /**
   * @return the user, when the password is theirs
   * @throws InvalidFieldException for a wrong password
   * @throws TooManyRequestsException after too many wrong guesses
   */
  User check(UUID userId, String password, String clientIp) {
    User user =
        users.findById(userId).orElseThrow(() -> new NotFoundException("Account not found."));
    if (loginThrottle.isLocked(user.email(), clientIp)) {
      throw new TooManyRequestsException("Too many failed attempts. Try again later.");
    }
    if (!passwordEncoder.matches(password, user.passwordHash())) {
      loginThrottle.recordFailure(user.email(), clientIp);
      throw new InvalidFieldException(FIELD, "The password is not correct.");
    }
    return user;
  }
}

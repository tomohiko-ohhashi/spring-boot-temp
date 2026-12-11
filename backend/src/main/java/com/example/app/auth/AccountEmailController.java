package com.example.app.auth;

import com.example.app.common.ApiPaths;
import com.example.app.common.TooManyRequestsException;
import com.example.app.ratelimit.RateLimit;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Links sent by email: confirming the address and resetting a forgotten password. */
@RestController
@Tag(name = "auth")
public class AccountEmailController {

  private final EmailVerificationService emailVerification;
  private final PasswordResetService passwordReset;
  private final UserMapper users;

  AccountEmailController(
      EmailVerificationService emailVerification,
      PasswordResetService passwordReset,
      UserMapper users) {
    this.emailVerification = emailVerification;
    this.passwordReset = passwordReset;
    this.users = users;
  }

  @Operation(summary = "Confirm the email address with the token from the link")
  @PostMapping(ApiPaths.AUTH_VERIFY_EMAIL)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void verifyEmail(@Valid @RequestBody AuthDtos.VerifyEmailRequest body) {
    emailVerification.confirm(body.token());
  }

  @Operation(summary = "Send the confirmation link again to the logged-in user")
  @RateLimit("email")
  @PostMapping(ApiPaths.AUTH_VERIFY_EMAIL_RESEND)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void resendVerification(@AuthenticationPrincipal AppUserPrincipal principal) {
    User user =
        users
            .findById(principal.id())
            .orElseThrow(() -> new BadCredentialsException("User no longer exists"));
    if (!emailVerification.sendLink(user)) {
      throw new TooManyRequestsException("A link was just sent. Wait a minute and try again.");
    }
  }

  @Operation(
      summary = "Email a password reset link",
      description =
          "Always answers 204, whether or not the address has an account, so it cannot be used"
              + " to find out who is registered.")
  @RateLimit("email")
  @PostMapping(ApiPaths.AUTH_PASSWORD_RESET)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void requestPasswordReset(@Valid @RequestBody AuthDtos.PasswordResetRequest body) {
    passwordReset.requestLink(body.email());
  }

  @Operation(
      summary = "Set a new password with the token from the link",
      description = "Logs the user out on every device; they log in again with the new password.")
  @PostMapping(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void confirmPasswordReset(@Valid @RequestBody AuthDtos.PasswordResetConfirmRequest body) {
    passwordReset.reset(body.token(), body.newPassword());
  }
}

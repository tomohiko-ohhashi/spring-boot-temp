package com.example.app.auth;

import com.example.app.auth.MfaDtos.PasswordConfirmRequest;
import com.example.app.auth.PasskeyDtos.PasskeyResponse;
import com.example.app.auth.PasskeyDtos.RegisterPasskeyRequest;
import com.example.app.common.ApiPaths;
import com.example.app.common.NotFoundException;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in user's passkeys. Logging in with one is in {@link AuthController}. */
@RestController
@Tag(name = "account")
public class PasskeyController {

  private final PasskeyService passkeys;
  private final UserMapper users;

  PasskeyController(PasskeyService passkeys, UserMapper users) {
    this.passkeys = passkeys;
    this.users = users;
  }

  @Operation(summary = "The user's passkeys, most recently used first")
  @GetMapping(ApiPaths.ACCOUNT_PASSKEYS)
  public List<PasskeyResponse> list(@AuthenticationPrincipal AppUserPrincipal principal) {
    return passkeys.list(principal.id());
  }

  @Operation(
      summary = "Start adding a passkey",
      description =
          "Needs the current password. Returns the options for navigator.credentials.create()"
              + " (PublicKeyCredentialCreationOptionsJSON); then send the result to POST"
              + " /api/account/passkeys.")
  @PostMapping(ApiPaths.ACCOUNT_PASSKEY_OPTIONS)
  public Map<String, Object> registrationOptions(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody PasswordConfirmRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return passkeys.registrationOptions(principal.id(), body.currentPassword(), request, response);
  }

  @Operation(
      summary = "Add the passkey the browser created",
      description = "409 when the options expired or were never asked for.")
  @PostMapping(ApiPaths.ACCOUNT_PASSKEYS)
  @ResponseStatus(HttpStatus.CREATED)
  public PasskeyResponse register(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody RegisterPasskeyRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return passkeys.register(
        user(principal.id()), body.credential(), body.label(), request, response);
  }

  @Operation(summary = "Remove a passkey", description = "It can no longer log in.")
  @DeleteMapping(ApiPaths.ACCOUNT_PASSKEY)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable String id) {
    passkeys.delete(user(principal.id()), id);
  }

  private User user(UUID id) {
    return users.findById(id).orElseThrow(() -> new NotFoundException("error.notFound.account"));
  }
}

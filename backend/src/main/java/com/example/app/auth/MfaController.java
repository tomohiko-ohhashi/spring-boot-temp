package com.example.app.auth;

import com.example.app.auth.MfaDtos.BackupCodesResponse;
import com.example.app.auth.MfaDtos.MfaEnableRequest;
import com.example.app.auth.MfaDtos.MfaSetupResponse;
import com.example.app.auth.MfaDtos.MfaStatusResponse;
import com.example.app.auth.MfaDtos.PasswordConfirmRequest;
import com.example.app.common.ApiPaths;
import com.example.app.common.NotFoundException;
import com.example.app.user.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in user's two-factor authentication. */
@RestController
@Tag(name = "account")
public class MfaController {

  private final MfaService mfa;
  private final UserMapper users;

  MfaController(MfaService mfa, UserMapper users) {
    this.mfa = mfa;
    this.users = users;
  }

  @Operation(summary = "Whether two-factor authentication is on")
  @GetMapping(ApiPaths.ACCOUNT_MFA)
  public MfaStatusResponse status(@AuthenticationPrincipal AppUserPrincipal principal) {
    return mfa.status(principal.id());
  }

  @Operation(
      summary = "Start setting up an authenticator app",
      description =
          "Needs the current password. Returns a new secret and its otpauth:// URI for a QR code."
              + " Login does not change until the setup is finished with a code. 409 when it is"
              + " already on.")
  @PostMapping(ApiPaths.ACCOUNT_MFA_SETUP)
  public MfaSetupResponse setup(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody PasswordConfirmRequest body,
      HttpServletRequest request) {
    return mfa.startSetup(principal.id(), body.currentPassword(), request.getRemoteAddr());
  }

  @Operation(
      summary = "Finish the setup with a code from the app",
      description =
          "Turns two-factor authentication on and returns ten backup codes. They are shown only"
              + " this once.")
  @PostMapping(ApiPaths.ACCOUNT_MFA_ENABLE)
  public BackupCodesResponse enable(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody MfaEnableRequest body) {
    var user =
        users
            .findById(principal.id())
            .orElseThrow(() -> new NotFoundException("error.notFound.account"));
    return new BackupCodesResponse(mfa.enable(user, body.code()));
  }

  @Operation(summary = "Turn two-factor authentication off", description = "Needs the password.")
  @PostMapping(ApiPaths.ACCOUNT_MFA_DISABLE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void disable(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody PasswordConfirmRequest body,
      HttpServletRequest request) {
    mfa.disable(principal.id(), body.currentPassword(), request.getRemoteAddr());
  }

  @Operation(
      summary = "Replace the backup codes",
      description = "Needs the password. The old codes stop working; the new ones are shown once.")
  @PostMapping(ApiPaths.ACCOUNT_MFA_BACKUP_CODES)
  public BackupCodesResponse regenerateBackupCodes(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody PasswordConfirmRequest body,
      HttpServletRequest request) {
    return new BackupCodesResponse(
        mfa.regenerateBackupCodes(principal.id(), body.currentPassword(), request.getRemoteAddr()));
  }
}

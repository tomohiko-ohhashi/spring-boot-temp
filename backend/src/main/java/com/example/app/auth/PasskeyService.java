package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.auth.PasskeyDtos.PasskeyResponse;
import com.example.app.auth.PasskeyMapper.Passkey;
import com.example.app.auth.PasskeyMapper.PasskeyUser;
import com.example.app.common.ConflictException;
import com.example.app.common.InvalidFieldException;
import com.example.app.common.NotFoundException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.notification.NotificationService;
import com.example.app.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.authentication.HttpSessionPublicKeyCredentialRequestOptionsRepository;
import org.springframework.security.web.webauthn.authentication.PublicKeyCredentialRequestOptionsRepository;
import org.springframework.security.web.webauthn.management.ImmutablePublicKeyCredentialCreationOptionsRequest;
import org.springframework.security.web.webauthn.management.ImmutablePublicKeyCredentialRequestOptionsRequest;
import org.springframework.security.web.webauthn.management.ImmutableRelyingPartyRegistrationRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyAuthenticationRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyPublicKey;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;
import org.springframework.security.web.webauthn.registration.HttpSessionPublicKeyCredentialCreationOptionsRepository;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Passkeys (WebAuthn): the private key stays on the user's phone, computer or security key, and
 * logging in takes the device's screen lock. Nothing secret is stored here, and a passkey only
 * works on this site, so it cannot be phished.
 *
 * <p>The checks themselves (challenge, origin, signature, counter) are Spring Security's {@code
 * Webauthn4JRelyingPartyOperations}; this class adds the account rules. Every ceremony is two
 * requests: the options (with a one-time challenge, kept in the session) and the answer.
 *
 * <p>User verification (PIN, fingerprint, face) is required, so a passkey counts as two factors: a
 * passkey login skips the password and the two-factor code.
 */
@Service
class PasskeyService {

  private static final String CREDENTIAL = "credential";

  /** Where in-app security notices point: the page with these settings. */
  private static final String ACCOUNT_PAGE = "/account";

  private final Webauthn4JRelyingPartyOperations relyingParty;
  private final PasskeyMapper passkeys;
  private final PasskeyJson json;
  private final CurrentPasswordCheck passwordCheck;
  private final Mailer mailer;
  private final NotificationService notifications;
  private final PublicKeyCredentialCreationOptionsRepository creationOptions =
      new HttpSessionPublicKeyCredentialCreationOptionsRepository();
  private final PublicKeyCredentialRequestOptionsRepository requestOptions =
      new HttpSessionPublicKeyCredentialRequestOptionsRepository();
  private final AuditLog audit;

  PasskeyService(
      PasskeyMapper passkeys,
      PasskeyJson json,
      CurrentPasswordCheck passwordCheck,
      Mailer mailer,
      NotificationService notifications,
      SecurityProperties properties,
      AuditLog audit) {
    this.passkeys = passkeys;
    this.json = json;
    this.passwordCheck = passwordCheck;
    this.mailer = mailer;
    this.notifications = notifications;
    this.relyingParty =
        new Webauthn4JRelyingPartyOperations(
            new PasskeyRepositories.UserEntities(passkeys),
            new PasskeyRepositories.Credentials(passkeys),
            PublicKeyCredentialRpEntity.builder()
                .id(properties.passkeyRpId())
                .name(properties.mfaIssuer())
                .build(),
            properties.passkeyOrigins());
    relyingParty.setCustomizeCreationOptions(options ->
        options.authenticatorSelection(
            AuthenticatorSelectionCriteria.builder()
                .residentKey(ResidentKeyRequirement.REQUIRED)
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build()));
    relyingParty.setCustomizeRequestOptions(
        options -> options.userVerification(UserVerificationRequirement.REQUIRED));
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  List<PasskeyResponse> list(UUID userId) {
    return passkeys.findByUserId(userId).stream().map(PasskeyService::toResponse).toList();
  }

  /**
   * Starts adding a passkey. Needs the current password: a passkey is a way in, so an open session
   * alone must not be enough to add one.
   *
   * @return the options for {@code navigator.credentials.create()}, as JSON
   */
  @Transactional
  Map<String, Object> registrationOptions(
      UUID userId,
      String currentPassword,
      HttpServletRequest request,
      HttpServletResponse response) {
    User user = passwordCheck.check(userId, currentPassword, request.getRemoteAddr());
    // Create the user handle here rather than let Spring do it, so the prompt shows the display
    // name. The WebAuthn user name is the email address (see PasskeyRepositories).
    if (passkeys.findUserByEmail(user.email()).map(PasskeyUser::userHandle).isEmpty()) {
      passkeys.insertUser(userId, Bytes.random().getBytes());
    }
    var authentication =
        UsernamePasswordAuthenticationToken.authenticated(user.email(), null, List.of());
    PublicKeyCredentialCreationOptions options =
        relyingParty.createPublicKeyCredentialCreationOptions(
            new ImmutablePublicKeyCredentialCreationOptionsRequest(authentication));
    creationOptions.save(request, response, options);
    return json.toMap(options);
  }

  /** Checks the new passkey against the options handed out before and stores it. */
  @Transactional
  PasskeyResponse register(
      User user,
      Map<String, Object> credential,
      String label,
      HttpServletRequest request,
      HttpServletResponse response) {
    PublicKeyCredentialCreationOptions options = creationOptions.load(request);
    creationOptions.save(request, response, null);
    if (options == null || !options.getUser().getName().equals(user.email())) {
      throw new ConflictException("The passkey prompt expired. Start again.");
    }
    byte[] credentialId;
    try {
      credentialId =
          relyingParty
              .registerCredential(
                  new ImmutableRelyingPartyRegistrationRequest(
                      options,
                      new RelyingPartyPublicKey(json.attestation(credential), label.trim())))
              .getCredentialId()
              .getBytes();
    } catch (RuntimeException e) {
      throw new InvalidFieldException(CREDENTIAL, "The passkey could not be checked. Try again.");
    }
    Passkey saved =
        passkeys
            .findById(credentialId)
            .orElseThrow(() -> new IllegalStateException("Passkey not stored"));
    audit
        .event(AuditAction.PASSKEY_ADDED)
        .target("user", user.id())
        .detail("label", label.trim())
        .record();
    notify(user, "A passkey was added", "A passkey named \"" + label.trim() + "\" was added.");
    return toResponse(saved);
  }

  @Transactional
  void delete(User user, String id) {
    byte[] credentialId;
    try {
      credentialId = Base64.getUrlDecoder().decode(id);
    } catch (IllegalArgumentException e) {
      throw notFound();
    }
    if (passkeys.delete(user.id(), credentialId) == 0) {
      throw notFound();
    }
    audit.event(AuditAction.PASSKEY_REMOVED).target("user", user.id()).record();
    notify(user, "A passkey was removed", "A passkey can no longer be used to log in.");
  }

  /**
   * Starts a passkey login. No user is named: the browser offers the passkeys it has for this site
   * (discoverable credentials), so the page cannot be used to probe for accounts.
   *
   * @return the options for {@code navigator.credentials.get()}, as JSON
   */
  Map<String, Object> loginOptions(HttpServletRequest request, HttpServletResponse response) {
    PublicKeyCredentialRequestOptions options =
        relyingParty.createCredentialRequestOptions(
            new ImmutablePublicKeyCredentialRequestOptionsRequest(null));
    requestOptions.save(request, response, options);
    return json.toMap(options);
  }

  /**
   * Checks a passkey login against the options handed out before.
   *
   * @return the email address of the user it belongs to
   * @throws BadCredentialsException when it does not check out
   */
  @Transactional
  String authenticate(
      Map<String, Object> credential, HttpServletRequest request, HttpServletResponse response) {
    PublicKeyCredentialRequestOptions options = requestOptions.load(request);
    requestOptions.save(request, response, null);
    if (options == null) {
      throw new BadCredentialsException("No passkey login was started");
    }
    PublicKeyCredentialUserEntity userEntity;
    try {
      userEntity =
          relyingParty.authenticate(
              new RelyingPartyAuthenticationRequest(options, json.assertion(credential)));
    } catch (RuntimeException e) {
      throw new BadCredentialsException("Passkey not accepted", e);
    }
    return userEntity.getName();
  }

  private void notify(User user, String subject, String what) {
    notifications.notify(user.id(), subject, what, ACCOUNT_PAGE);
    mailer.send(
        user.email(),
        subject,
        """
        Hello %s,

        %s

        If this was not you, change your password right away: %s
        """
            .formatted(user.displayName(), what, mailer.page("/forgot-password")));
  }

  private static PasskeyResponse toResponse(Passkey passkey) {
    return new PasskeyResponse(
        new Bytes(passkey.credentialId()).toBase64UrlString(),
        passkey.label(),
        passkey.createdAt(),
        passkey.lastUsedAt(),
        passkey.backupState());
  }

  private static NotFoundException notFound() {
    return new NotFoundException("Passkey not found.");
  }
}

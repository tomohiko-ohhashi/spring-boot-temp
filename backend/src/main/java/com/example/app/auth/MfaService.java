package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.auth.MfaDtos.MfaSetupResponse;
import com.example.app.auth.MfaDtos.MfaStatusResponse;
import com.example.app.auth.MfaMapper.StoredSecret;
import com.example.app.common.ConflictException;
import com.example.app.common.InvalidFieldException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.notification.NotificationService;
import com.example.app.user.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Two-factor authentication: after the password, login asks for a 6-digit code from an
 * authenticator app (Google Authenticator, 1Password, ...) or for one of ten backup codes.
 *
 * <p>Turning it on takes two steps, so nobody is locked out by an app that was not set up: {@link
 * #startSetup} hands out a secret, and {@link #enable} switches it on only once the app shows a
 * working code. Turning it off, and new backup codes, need the current password.
 */
@Service
public class MfaService {

  /** The request field codes are sent in; errors are reported under this name. */
  static final String CODE = "code";

  static final int BACKUP_CODE_COUNT = 10;

  /** Characters of a backup code: no 0/o, 1/l/i, which are easy to misread. */
  private static final char[] BACKUP_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz".toCharArray();

  /** 12 characters of 31 kinds: about 59 bits, too many to guess even from a leaked hash. */
  private static final int BACKUP_CODE_LENGTH = 12;

  private static final SecureRandom RANDOM = new SecureRandom();

  /** Where in-app security notices point: the page with these settings. */
  private static final String ACCOUNT_PAGE = "/account";

  private final MfaMapper mfa;
  private final MfaSecretCipher cipher;
  private final CurrentPasswordCheck passwordCheck;
  private final Mailer mailer;
  private final NotificationService notifications;
  private final SecurityProperties properties;
  private final Clock clock;
  private final AuditLog audit;

  MfaService(
      MfaMapper mfa,
      MfaSecretCipher cipher,
      CurrentPasswordCheck passwordCheck,
      Mailer mailer,
      NotificationService notifications,
      SecurityProperties properties,
      Clock clock,
      AuditLog audit) {
    this.mfa = mfa;
    this.cipher = cipher;
    this.passwordCheck = passwordCheck;
    this.mailer = mailer;
    this.notifications = notifications;
    this.properties = properties;
    this.clock = clock;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public boolean isEnabled(UUID userId) {
    return mfa.isEnabled(userId);
  }

  @Transactional(readOnly = true)
  MfaStatusResponse status(UUID userId) {
    return mfa.find(userId)
        .map(StoredSecret::enabledAt)
        .map(at -> new MfaStatusResponse(true, at, mfa.countUnusedBackupCodes(userId)))
        .orElseGet(() -> new MfaStatusResponse(false, null, 0));
  }

  /** Creates a secret for the user's app. Nothing changes at login until {@link #enable}. */
  @Transactional
  MfaSetupResponse startSetup(UUID userId, String currentPassword, String clientIp) {
    User user = passwordCheck.check(userId, currentPassword, clientIp);
    byte[] secret = new byte[Totp.SECRET_BYTES];
    RANDOM.nextBytes(secret);
    if (mfa.savePending(userId, cipher.encrypt(userId, secret), clock.instant()) == 0) {
      throw alreadyOn();
    }
    return new MfaSetupResponse(
        Totp.base32(secret), Totp.uri(properties.mfaIssuer(), user.email(), secret));
  }

  /**
   * Turns two-factor authentication on once the app shows a working code.
   *
   * @return the backup codes, which are never shown again
   */
  @Transactional
  List<String> enable(User user, String code) {
    StoredSecret stored =
        mfa.find(user.id()).orElseThrow(() -> new ConflictException("Start the setup first."));
    if (stored.enabledAt() != null) {
      throw alreadyOn();
    }
    OptionalLong step =
        Totp.verify(cipher.decrypt(user.id(), stored.secret()), normalize(code), clock.instant());
    if (step.isEmpty()) {
      throw wrongCode();
    }
    if (mfa.enable(user.id(), step.getAsLong(), clock.instant()) == 0) {
      throw alreadyOn();
    }
    List<String> codes = replaceBackupCodes(user.id());
    audit.event(AuditAction.MFA_ENABLED).target("user", user.id()).record();
    notify(
        user,
        "Two-factor authentication is on",
        "Logging in to your account now also asks for a code from your authenticator app.");
    return codes;
  }

  @Transactional
  void disable(UUID userId, String currentPassword, String clientIp) {
    User user = passwordCheck.check(userId, currentPassword, clientIp);
    if (!mfa.isEnabled(userId)) {
      throw new ConflictException("Two-factor authentication is already off.");
    }
    mfa.delete(userId);
    audit.event(AuditAction.MFA_DISABLED).target("user", userId).record();
    notify(
        user,
        "Two-factor authentication was turned off",
        "Logging in to your account now needs only your password.");
  }

  /** Replaces every backup code, used or not, e.g. when they run low or were seen by someone. */
  @Transactional
  List<String> regenerateBackupCodes(UUID userId, String currentPassword, String clientIp) {
    passwordCheck.check(userId, currentPassword, clientIp);
    if (!mfa.isEnabled(userId)) {
      throw new ConflictException("Turn on two-factor authentication first.");
    }
    audit.event(AuditAction.BACKUP_CODES_REPLACED).target("user", userId).record();
    return replaceBackupCodes(userId);
  }

  /**
   * Turns two-factor authentication off for a user who lost both their app and their backup codes.
   * They log in with their password and can set it up again.
   */
  @Transactional
  public void turnOffForUser(User user) {
    if (!mfa.isEnabled(user.id())) {
      throw new ConflictException("Two-factor authentication is already off for this user.");
    }
    mfa.delete(user.id());
    audit
        .event(AuditAction.USER_MFA_RESET)
        .target("user", user.id())
        .detail("email", user.email())
        .record();
    notify(
        user,
        "Two-factor authentication was turned off",
        "An administrator turned off two-factor authentication for your account. Logging in now"
            + " needs only your password.");
  }

  /**
   * Checks the second factor at login: a code from the app, or an unused backup code. Each code
   * works once.
   */
  @Transactional
  boolean verifyLogin(UUID userId, String input) {
    String code = normalize(input);
    if (Totp.isCode(code)) {
      Optional<StoredSecret> stored = mfa.find(userId);
      if (stored.isEmpty() || stored.get().enabledAt() == null) {
        return false;
      }
      OptionalLong step =
          Totp.verify(cipher.decrypt(userId, stored.get().secret()), code, clock.instant());
      return step.isPresent() && mfa.useStep(userId, step.getAsLong()) == 1;
    }
    return mfa.useBackupCode(userId, hash(code), clock.instant()) == 1;
  }

  static InvalidFieldException wrongCode() {
    return new InvalidFieldException(CODE, "The code is not correct.");
  }

  private List<String> replaceBackupCodes(UUID userId) {
    List<String> codes = new ArrayList<>(BACKUP_CODE_COUNT);
    List<byte[]> hashes = new ArrayList<>(BACKUP_CODE_COUNT);
    for (int i = 0; i < BACKUP_CODE_COUNT; i++) {
      String code = newBackupCode();
      hashes.add(hash(code));
      codes.add(code.substring(0, 4) + "-" + code.substring(4, 8) + "-" + code.substring(8));
    }
    mfa.deleteBackupCodes(userId);
    mfa.insertBackupCodes(userId, hashes);
    return codes;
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

  private static String newBackupCode() {
    char[] code = new char[BACKUP_CODE_LENGTH];
    for (int i = 0; i < code.length; i++) {
      code[i] = BACKUP_ALPHABET[RANDOM.nextInt(BACKUP_ALPHABET.length)];
    }
    return new String(code);
  }

  /** Apps show codes as "123 456" and backup codes are shown with dashes; accept either. */
  private static String normalize(String code) {
    return code.replaceAll("[\\s-]", "").toLowerCase(Locale.ROOT);
  }

  private static byte[] hash(String code) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is always available", e);
    }
  }

  private static ConflictException alreadyOn() {
    return new ConflictException("Two-factor authentication is already on.");
  }
}

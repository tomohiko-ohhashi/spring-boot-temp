package com.example.app.config;

import java.time.Duration;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Security settings ({@code app.security.*}).
 *
 * @param maxFailedLogins failed logins in a row, for one email from one client IP, before that pair
 *     is locked
 * @param lockDuration how long the pair stays locked
 * @param secureCookies send cookies with the Secure attribute (true behind HTTPS)
 * @param emailVerificationTtl how long an email confirmation link works
 * @param passwordResetTtl how long a password reset link works
 * @param emailResendCooldown the shortest gap between two links of one kind to one user, so the
 *     endpoints cannot be used to flood someone's inbox
 * @param mfaEncryptionKey encrypts the two-factor (TOTP) secrets in the database; at least 32
 *     characters. Never change it once users have turned two-factor authentication on: their
 *     secrets could no longer be read
 * @param mfaIssuer the name authenticator apps show next to the codes, and passkey prompts show
 * @param passkeyRpId the domain passkeys belong to: the site's host name, without scheme or port
 *     ({@code localhost} locally). Passkeys do not work on an IP address such as 127.0.0.1
 * @param passkeyOrigins the frontend's origins ({@code https://app.example.com}) that may use
 *     passkeys
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(
    @DefaultValue("5") int maxFailedLogins,
    @DefaultValue("15m") Duration lockDuration,
    @DefaultValue("false") boolean secureCookies,
    @DefaultValue("24h") Duration emailVerificationTtl,
    @DefaultValue("1h") Duration passwordResetTtl,
    @DefaultValue("60s") Duration emailResendCooldown,
    String mfaEncryptionKey,
    @DefaultValue("App") String mfaIssuer,
    @DefaultValue("localhost") String passkeyRpId,
    Set<String> passkeyOrigins) {}

package com.example.app.config;

import java.time.Duration;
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
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(
    @DefaultValue("5") int maxFailedLogins,
    @DefaultValue("15m") Duration lockDuration,
    @DefaultValue("false") boolean secureCookies,
    @DefaultValue("24h") Duration emailVerificationTtl,
    @DefaultValue("1h") Duration passwordResetTtl,
    @DefaultValue("60s") Duration emailResendCooldown) {}

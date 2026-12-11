package com.example.app.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Security settings ({@code app.security.*}).
 *
 * @param maxFailedLogins failed logins in a row before the account is locked
 * @param lockDuration how long a locked account stays locked
 * @param secureCookies send cookies with the Secure attribute (true behind HTTPS)
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(
    @DefaultValue("5") int maxFailedLogins,
    @DefaultValue("15m") Duration lockDuration,
    @DefaultValue("false") boolean secureCookies) {}

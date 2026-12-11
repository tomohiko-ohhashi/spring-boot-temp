package com.example.app.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Outgoing mail settings ({@code app.mail.*}). The SMTP server itself is {@code spring.mail.*}.
 *
 * @param from the sender address
 * @param linkBaseUrl where the frontend is reachable; links in emails start with it
 * @param appName the product name, shown in the email header and as the sender's name
 */
@ConfigurationProperties("app.mail")
public record MailSettings(
    @DefaultValue("no-reply@example.com") String from,
    @DefaultValue("http://localhost:3000") String linkBaseUrl,
    @DefaultValue("App") String appName) {}

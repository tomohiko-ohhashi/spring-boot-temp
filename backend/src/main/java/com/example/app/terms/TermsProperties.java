package com.example.app.terms;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The terms of service and privacy policy ({@code app.terms.*}).
 *
 * @param version the current version, such as the date it takes effect. Change it whenever the text
 *     at /terms or /privacy changes: every user is then asked to agree again at their next visit.
 */
@ConfigurationProperties("app.terms")
public record TermsProperties(@DefaultValue("2026-12-01") String version) {}

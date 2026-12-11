package com.example.app.integration.webhook;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Incoming webhooks ({@code app.webhooks.*}).
 *
 * @param inventorySecret the secret the inventory system signs with; blank turns the endpoint off
 *     (it answers 404)
 * @param tolerance how far {@code webhook-timestamp} may be from now; older messages are refused,
 *     so a captured request cannot be replayed later
 * @param retention received event ids are kept this long to drop repeats
 */
@ConfigurationProperties("app.webhooks")
public record WebhookProperties(
    @Nullable String inventorySecret,
    @DefaultValue("5m") Duration tolerance,
    @DefaultValue("30d") Duration retention) {}

package com.example.app.user;

import java.util.UUID;

/**
 * Published when an account is deleted. Data that the database does not cascade (Valkey keys,
 * files, external systems) is cleaned up by listeners, so the account code does not need to know
 * every feature.
 */
public record UserDeletedEvent(UUID userId) {}

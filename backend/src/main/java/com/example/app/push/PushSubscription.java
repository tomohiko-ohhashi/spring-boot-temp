package com.example.app.push;

import java.util.UUID;

/** A browser to send a user's notifications to (a row of {@code push_subscriptions}). */
record PushSubscription(UUID id, UUID userId, String endpoint, String p256dh, String auth) {}

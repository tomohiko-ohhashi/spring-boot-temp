/**
 * Web Push: notifications that reach a browser even when the app is closed. The app speaks the
 * standard protocol itself (RFC 8030 to send, RFC 8291 to encrypt, RFC 8292 VAPID to identify the
 * server) with the JDK's own cryptography, so it works with every browser's push service and needs
 * no cloud SDK.
 *
 * <p>Nothing in this package is null unless it is annotated {@code @Nullable}.
 */
@NullMarked
package com.example.app.push;

import org.jspecify.annotations.NullMarked;

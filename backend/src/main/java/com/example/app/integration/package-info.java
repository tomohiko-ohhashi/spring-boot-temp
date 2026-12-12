/**
 * Talking to other systems. {@code exchangerate} calls another service (an HTTP interface client
 * with timeouts, retries and a fallback); {@code webhook} receives events from one (signature
 * check, replay window, idempotency, then the task queue).
 *
 * <p>Nothing in this package is null unless it is annotated {@code @Nullable}.
 */
@NullMarked
package com.example.app.integration;

import org.jspecify.annotations.NullMarked;

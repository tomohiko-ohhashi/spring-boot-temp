/**
 * Scheduled jobs: {@code @Scheduled} methods anywhere in the app, each with {@code @SchedulerLock}
 * so that one instance runs it at a time. Longer jobs belong in the batch package instead.
 */
@NullMarked
package com.example.app.scheduling;

import org.jspecify.annotations.NullMarked;

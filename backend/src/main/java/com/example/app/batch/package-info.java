/**
 * Spring Batch jobs: long or heavy work that should not run inside the web app. The same image runs
 * them with the {@code batch} profile as a separate process (on AWS an ECS task started by
 * EventBridge Scheduler), which runs one job, records it in the BATCH_* tables and exits with 0 on
 * success or 1 on failure.
 */
@NullMarked
package com.example.app.batch;

import org.jspecify.annotations.NullMarked;

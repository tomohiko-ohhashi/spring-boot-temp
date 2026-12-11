/**
 * A task queue in PostgreSQL. A change that needs follow-up work (delete files from storage, send
 * something, call another system) adds a task in its own transaction; workers on every instance run
 * it soon after, retry it with a growing delay when it fails, and keep it for inspection when it
 * keeps failing. No extra infrastructure: the table is {@code task_queue}.
 */
@NullMarked
package com.example.app.queue;

import org.jspecify.annotations.NullMarked;

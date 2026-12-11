package com.example.app.queue;

import java.util.UUID;

/** A row of {@code task_queue} that the worker has taken (see V12__create_background_jobs.sql). */
record QueuedTask(UUID id, String type, String payload, int attempts) {}

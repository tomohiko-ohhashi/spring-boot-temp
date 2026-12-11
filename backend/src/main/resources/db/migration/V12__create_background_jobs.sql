-- ShedLock: a scheduled job (cleanup of old rows, ...) runs on one backend instance at a time.
-- Each job's row is its lock; ShedLock uses the database clock, so instances need not agree.
CREATE TABLE shedlock (
    name       varchar(64)  PRIMARY KEY,
    lock_until timestamptz  NOT NULL,
    locked_at  timestamptz  NOT NULL,
    locked_by  varchar(255) NOT NULL
);

COMMENT ON TABLE shedlock IS 'Locks of scheduled jobs (ShedLock), one row per job';
COMMENT ON COLUMN shedlock.lock_until IS 'Another instance may run the job after this';
COMMENT ON COLUMN shedlock.locked_by IS 'Host name of the instance that last ran it';

-- Work to do later, written in the same transaction as the change that needs it (an "outbox"):
-- if the change rolls back, so does the task. Workers on every instance take tasks with
-- FOR UPDATE SKIP LOCKED, so each task runs once even with many instances.
CREATE TABLE task_queue (
    id         uuid         PRIMARY KEY DEFAULT uuidv7(),
    type       varchar(100) NOT NULL,
    payload    jsonb        NOT NULL DEFAULT '{}',
    run_at     timestamptz  NOT NULL DEFAULT now(),
    attempts   integer      NOT NULL DEFAULT 0,
    last_error text,
    failed_at  timestamptz,
    created_at timestamptz  NOT NULL DEFAULT now()
);

-- Serves the worker's "next task due" query; failed tasks are left out.
CREATE INDEX task_queue_due_idx ON task_queue (run_at) WHERE failed_at IS NULL;

COMMENT ON TABLE task_queue IS 'Background tasks; a row is deleted once its task succeeds';
COMMENT ON COLUMN task_queue.type IS 'Which TaskHandler runs it, e.g. storage.delete-prefix';
COMMENT ON COLUMN task_queue.payload IS 'The handler''s input as JSON';
COMMENT ON COLUMN task_queue.run_at IS 'Not run before this; moved back after each failure';
COMMENT ON COLUMN task_queue.attempts IS 'Failed runs so far';
COMMENT ON COLUMN task_queue.failed_at IS 'Set when out of attempts: kept for inspection, not retried';

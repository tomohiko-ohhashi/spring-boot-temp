-- Webhooks received from other systems, one row per event id: a sender retries until it gets a
-- 2xx, so the same event can arrive more than once, and only its first arrival is processed.
CREATE TABLE webhook_events (
    source      varchar(50)  NOT NULL,
    event_id    varchar(200) NOT NULL,
    type        varchar(100) NOT NULL,
    received_at timestamptz  NOT NULL DEFAULT now(),
    PRIMARY KEY (source, event_id)
);

CREATE INDEX webhook_events_received_at_idx ON webhook_events (received_at);

COMMENT ON TABLE webhook_events IS 'Webhook events already received (idempotency); kept for 30 days';
COMMENT ON COLUMN webhook_events.source IS 'Which sender, e.g. inventory';
COMMENT ON COLUMN webhook_events.event_id IS 'The sender''s webhook-id header';

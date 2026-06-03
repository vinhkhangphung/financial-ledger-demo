CREATE TABLE events (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_id    UUID        NOT NULL,
    aggregate_type  VARCHAR     NOT NULL,
    event_type      VARCHAR     NOT NULL,
    event_version   INT         NOT NULL DEFAULT 1,
    version         BIGINT      NOT NULL,
    payload         JSONB       NOT NULL,
    correlation_id  UUID,
    causation_id    UUID,
    user_id         VARCHAR,
    occurred_at     TIMESTAMPTZ NOT NULL,
    recorded_at     TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    UNIQUE (aggregate_id, version)
);

CREATE INDEX idx_events_aggregate_type_event
    ON events (aggregate_type, event_type);

CREATE INDEX idx_events_occurred_at
    ON events (occurred_at);

CREATE INDEX idx_events_correlation_id
    ON events (correlation_id);

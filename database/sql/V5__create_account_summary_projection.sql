CREATE TABLE projection_account_summary (
    account_id UUID PRIMARY KEY,
    name TEXT NOT NULL,
    account_type VARCHAR(32) NOT NULL,
    currency TEXT NOT NULL,
    current_balance NUMERIC NOT NULL DEFAULT 0,
    transaction_count INTEGER NOT NULL DEFAULT 0 CHECK (transaction_count >= 0),
    last_activity_at TIMESTAMP,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    last_stream_version BIGINT NOT NULL CHECK (last_stream_version > 0),
    last_event_id UUID NOT NULL
);

CREATE INDEX idx_projection_account_summary_created
    ON projection_account_summary (created_at, account_id);

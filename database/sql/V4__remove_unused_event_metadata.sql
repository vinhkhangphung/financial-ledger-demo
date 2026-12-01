DROP INDEX idx_events_correlation_id;

ALTER TABLE events
    DROP COLUMN correlation_id,
    DROP COLUMN causation_id,
    DROP COLUMN user_id;

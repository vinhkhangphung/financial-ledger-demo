ALTER TABLE events RENAME COLUMN version TO stream_version;
ALTER TABLE events RENAME CONSTRAINT events_aggregate_id_version_key TO events_aggregate_id_stream_version_key;

ALTER TABLE events ADD CONSTRAINT events_stream_version_positive CHECK (stream_version > 0);

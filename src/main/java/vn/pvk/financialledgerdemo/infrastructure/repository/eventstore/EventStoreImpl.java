package vn.pvk.financialledgerdemo.infrastructure.repository.eventstore;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.JsonEventSerializer;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.OptimisticConcurrencyException;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.ProjectionRebuildLock;
import vn.pvk.financialledgerdemo.infrastructure.model.StoredEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class EventStoreImpl implements EventStore {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonEventSerializer serializer;

    private final ProjectionRebuildLock rebuildLock;

    private static final RowMapper<StoredEvent> ROW_MAPPER = (rs, rowNum) -> new StoredEvent(
            rs.getObject("id", UUID.class),
            rs.getObject("aggregate_id", UUID.class),
            rs.getString("aggregate_type"),
            rs.getString("event_type"),
            rs.getInt("event_version"),
            rs.getLong("stream_version"),
            rs.getString("payload"),
            rs.getObject("occurred_at", LocalDateTime.class),
            rs.getObject("recorded_at", LocalDateTime.class)
    );

    private static final String LOAD_STREAM_SQL = """
            SELECT *
            FROM events
            WHERE aggregate_id = CAST(:aggregateId AS uuid)
            ORDER BY stream_version
            """;

    private static final String LOAD_ALL_SQL = """
            SELECT *
            FROM events
            ORDER BY occurred_at, stream_version, id
            """;

    private static final String GET_STREAM_VERSION_SQL = """
            SELECT COALESCE(MAX(stream_version), 0)
            FROM events
            WHERE aggregate_id = CAST(:aggregateId AS uuid)
            """;

    private static final String LIST_AGGREGATE_IDS_SQL = """
            SELECT DISTINCT aggregate_id
            FROM events
            WHERE aggregate_type = :aggregateType
            ORDER BY aggregate_id
            """;

    private static final String INSERT_EVENT_SQL = """
            INSERT INTO events (id, aggregate_id, aggregate_type, event_type, event_version, stream_version,
                               payload, occurred_at, recorded_at)
            VALUES (:id, CAST(:aggregateId AS uuid), :aggregateType, :eventType, :eventVersion, :streamVersion,
                    CAST(:payload AS jsonb), :occurredAt, :recordedAt)
            """;

    @Override
    public List<RecordedEvent> loadStream(String aggregateId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("aggregateId", aggregateId);

        List<StoredEvent> rows = jdbcTemplate.query(LOAD_STREAM_SQL, params, ROW_MAPPER);

        return rows.stream()
                .map(this::toRecordedEvent)
                .toList();
    }

    @Override
    public List<RecordedEvent> loadAll() {
        List<StoredEvent> rows = jdbcTemplate.query(LOAD_ALL_SQL, ROW_MAPPER);

        return rows.stream()
                .map(this::toRecordedEvent)
                .toList();
    }

    @Override
    public List<String> listAggregateIds(String aggregateType) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("aggregateType", aggregateType);
        return jdbcTemplate.queryForList(LIST_AGGREGATE_IDS_SQL, params, UUID.class).stream()
                .map(UUID::toString)
                .toList();
    }

    @Override
    @Transactional
    public List<RecordedEvent> append(String aggregateId, long expectedVersion, List<Event> events) {
        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected stream version must not be negative");
        }
        if (events == null || events.isEmpty()) {
            return List.of();
        }

        for (Event event : events) {
            if (!aggregateId.equals(event.aggregateId())) {
                throw new IllegalArgumentException("Event aggregate ID does not match stream " + aggregateId);
            }
        }

        rebuildLock.forAppend();
        long currentVersion = getStreamVersion(aggregateId);

        if (expectedVersion != currentVersion) {
            throw new OptimisticConcurrencyException("Expected version %s but current version is %s for aggregate %s"
                            .formatted(expectedVersion, currentVersion, aggregateId));
        }

        long nextVersion = currentVersion;
        List<RecordedEvent> recorded = new ArrayList<>(events.size());
        for (Event event : events) {
            nextVersion++;
            String payload = serializer.serialize(event);

            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("id", event.eventId())
                    .addValue("aggregateId", event.aggregateId())
                    .addValue("aggregateType", event.aggregateType())
                    .addValue("eventType", event.eventType())
                    .addValue("eventVersion", 1)
                    .addValue("streamVersion", nextVersion)
                    .addValue("payload", payload)
                    .addValue("occurredAt", event.occurredAt())
                    .addValue("recordedAt", LocalDateTime.now());

            try {
                jdbcTemplate.update(INSERT_EVENT_SQL, params);
                recorded.add(new RecordedEvent(event, nextVersion));
            } catch (DuplicateKeyException e) {
                if (e.getMessage() == null || !e.getMessage().contains("events_aggregate_id_stream_version_key")) {
                    throw e;
                }
                throw new OptimisticConcurrencyException("Stream version changed while appending to " + aggregateId, e);
            }
        }
        return List.copyOf(recorded);
    }

    @Override
    public long getStreamVersion(String aggregateId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("aggregateId", aggregateId);

        Long version = jdbcTemplate.queryForObject(GET_STREAM_VERSION_SQL, params, Long.class);
        return version != null ? version : 0L;
    }

    private RecordedEvent toRecordedEvent(StoredEvent row) {
        Event event = serializer.deserialize(row.eventType(), row.payload());
        if (!Objects.equals(row.id(), event.eventId())
                || !Objects.equals(row.aggregateId().toString(), event.aggregateId())
                || !Objects.equals(row.aggregateType(), event.aggregateType())
                || !Objects.equals(row.eventType(), event.eventType())) {
            throw new IllegalStateException("Event payload does not match stored metadata for " + row.id());
        }
        return new RecordedEvent(event, row.streamVersion());
    }
}

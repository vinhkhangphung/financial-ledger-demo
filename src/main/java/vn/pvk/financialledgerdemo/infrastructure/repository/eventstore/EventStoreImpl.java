package vn.pvk.financialledgerdemo.infrastructure.repository.eventstore;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.JsonEventSerializer;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.OptimisticConcurrencyException;
import vn.pvk.financialledgerdemo.infrastructure.model.StoredEvent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class EventStoreImpl implements EventStore {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonEventSerializer serializer;

    private static final RowMapper<StoredEvent> ROW_MAPPER = (rs, rowNum) -> new StoredEvent(
            rs.getObject("id", UUID.class),
            rs.getObject("aggregate_id", UUID.class),
            rs.getString("aggregate_type"),
            rs.getString("event_type"),
            rs.getInt("event_version"),
            rs.getLong("version"),
            rs.getString("payload"),
            rs.getObject("correlation_id", UUID.class),
            rs.getObject("causation_id", UUID.class),
            rs.getString("user_id"),
            rs.getObject("occurred_at", LocalDateTime.class),
            rs.getObject("recorded_at", LocalDateTime.class)
    );

    private static final String LOAD_STREAM_SQL = """
            SELECT *
            FROM events
            WHERE aggregate_id = CAST(:aggregateId AS uuid)
            ORDER BY version
            """;

    private static final String LOAD_ALL_SQL = """
            SELECT *
            FROM events
            ORDER BY occurred_at , version
            """;

    private static final String GET_STREAM_VERSION_SQL = """
            SELECT COALESCE(MAX(version), 0)
            FROM events
            WHERE aggregate_id = CAST(:aggregateId AS uuid)
            """;

    private static final String INSERT_EVENT_SQL = """
            INSERT INTO events (id, aggregate_id, aggregate_type, event_type, event_version, version,
                               payload, occurred_at, recorded_at)
            VALUES (:id, CAST(:aggregateId AS uuid), :aggregateType, :eventType, :eventVersion, :version,
                    CAST(:payload AS jsonb), :occurredAt, :recordedAt)
            """;

    @Override
    public List<Event> loadStream(String aggregateId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("aggregateId", aggregateId);

        List<StoredEvent> rows = jdbcTemplate.query(LOAD_STREAM_SQL, params, ROW_MAPPER);

        return rows.stream()
                .map(row -> serializer.deserialize(row.eventType(), row.payload()))
                .toList();
    }

    @Override
    public List<Event> loadAll() {
        List<StoredEvent> rows = jdbcTemplate.query(LOAD_ALL_SQL, ROW_MAPPER);

        return rows.stream()
                .map(row -> serializer.deserialize(row.eventType(), row.payload()))
                .toList();
    }

    @Override
    @Transactional
    public void append(String aggregateId, Long expectedVersion, List<Event> events) {
        if (events == null || events.isEmpty()) {
            return;
        }

        Long currentVersion = getStreamVersion(aggregateId);

        if (expectedVersion != null && !expectedVersion.equals(currentVersion)) {
            throw new OptimisticConcurrencyException("Expected version %s but current version is %s for aggregate %s"
                            .formatted(expectedVersion, currentVersion, aggregateId));
        }

        long nextVersion = currentVersion;
        for (Event event : events) {
            nextVersion++;
            String payload = serializer.serialize(event);

            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("id", event.eventId())
                    .addValue("aggregateId", event.aggregateId())
                    .addValue("aggregateType", event.aggregateType())
                    .addValue("eventType", event.eventType())
                    .addValue("eventVersion", 1)
                    .addValue("version", nextVersion)
                    .addValue("payload", payload)
                    .addValue("occurredAt", event.occurredAt())
                    .addValue("recordedAt", LocalDateTime.now());

            jdbcTemplate.update(INSERT_EVENT_SQL, params);
        }
    }

    @Override
    public Long getStreamVersion(String aggregateId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("aggregateId", aggregateId);

        Long version = jdbcTemplate.queryForObject(GET_STREAM_VERSION_SQL, params, Long.class);
        return version != null ? version : 0L;
    }
}

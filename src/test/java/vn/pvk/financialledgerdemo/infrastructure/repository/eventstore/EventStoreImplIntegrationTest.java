package vn.pvk.financialledgerdemo.infrastructure.repository.eventstore;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.pvk.financialledgerdemo.testsupport.PostgresIntegrationTest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.domain.event.AccountRenamed;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.JsonEventSerializer;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.OptimisticConcurrencyException;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.ProjectionRebuildLock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@PostgresIntegrationTest
@Transactional
class EventStoreImplIntegrationTest {

    @Autowired
    EventStore eventStore;

    @Autowired
    NamedParameterJdbcTemplate jdbcTemplate;

    @Autowired
    JsonEventSerializer serializer;

    @Autowired
    ProjectionRebuildLock rebuildLock;

    @Test
    void storesAndLoadsCanonicalStreamVersions() {
        String aggregateId = UUID.randomUUID().toString();
        AccountCreated created = created(aggregateId);
        AccountRenamed renamed = renamed(aggregateId);

        assertEquals(List.of(new RecordedEvent(created, 1), new RecordedEvent(renamed, 2)),
                eventStore.append(aggregateId, 0, List.of(created, renamed)));

        assertEquals(List.of(new RecordedEvent(created, 1), new RecordedEvent(renamed, 2)),
                eventStore.loadStream(aggregateId));
        assertEquals(2L, eventStore.getStreamVersion(aggregateId));
        assertEquals(List.of(aggregateId), eventStore.listAggregateIds("ACCOUNT").stream()
                .filter(aggregateId::equals).toList());
        assertEquals(List.of(1L, 2L), eventStore.loadAll().stream()
                .filter(entry -> aggregateId.equals(entry.event().aggregateId()))
                .map(RecordedEvent::streamVersion)
                .toList());
    }

    @Test
    void rejectsAnOutdatedExpectedVersion() {
        String aggregateId = UUID.randomUUID().toString();
        AccountCreated created = created(aggregateId);
        AccountRenamed winner = renamed(aggregateId);
        eventStore.append(aggregateId, 0, List.of(created));
        eventStore.append(aggregateId, 1, List.of(winner));

        assertThrows(OptimisticConcurrencyException.class,
                () -> eventStore.append(aggregateId, 1, List.of(renamed(aggregateId))));
        assertEquals(List.of(new RecordedEvent(created, 1), new RecordedEvent(winner, 2)),
                eventStore.loadStream(aggregateId));
    }

    @Test
    void translatesAStreamPositionCollisionAfterAStaleRead() {
        String aggregateId = UUID.randomUUID().toString();
        eventStore.append(aggregateId, 0, List.of(created(aggregateId)));
        EventStoreImpl staleWriter = new EventStoreImpl(jdbcTemplate, serializer, rebuildLock) {
            @Override
            public long getStreamVersion(String ignoredAggregateId) {
                return 0;
            }
        };

        assertThrows(OptimisticConcurrencyException.class,
                () -> staleWriter.append(aggregateId, 0, List.of(renamed(aggregateId))));
    }

    private static AccountCreated created(String aggregateId) {
        return new AccountCreated(UUID.randomUUID(), aggregateId, "ACCOUNT",
                LocalDateTime.parse("2025-01-02T03:04:05"), "Checking", "BANK", "USD");
    }

    private static AccountRenamed renamed(String aggregateId) {
        return new AccountRenamed(UUID.randomUUID(), aggregateId, "ACCOUNT",
                LocalDateTime.parse("2025-01-02T04:05:06"), "New", LocalDateTime.parse("2025-01-02T04:05:06"));
    }
}

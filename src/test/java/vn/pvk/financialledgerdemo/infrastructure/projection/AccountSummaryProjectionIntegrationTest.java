package vn.pvk.financialledgerdemo.infrastructure.projection;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.pvk.financialledgerdemo.testsupport.PostgresIntegrationTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.domain.event.*;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@PostgresIntegrationTest
@Transactional
class AccountSummaryProjectionIntegrationTest {
    @Autowired EventStore eventStore;
    @Autowired ProjectionUpdater updater;
    @Autowired AccountSummaryRepository repository;
    @Autowired AccountSummaryRebuildService rebuildService;
    @Autowired JdbcTemplate jdbc;

    @Test
    void allEightEventsMatchAggregateReplayAndRebuild() {
        String id = UUID.randomUUID().toString();
        String otherId = UUID.randomUUID().toString();
        AccountAggregate working = AccountAggregate.forCreation();
        long version = 0;
        version = append(id, version, working.createAccount(id, "Checking", "BANK", "VND"));
        version = append(id, version, working.recordIncome("income", new BigDecimal("100.25"),
                "Salary", "SALARY", LocalDateTime.parse("2025-01-10T10:00:00.123456789")));
        assertEquals("2025-01-10T10:00:00.123456", find(id).lastActivityAt());
        version = append(id, version, working.recordExpense("expense", new BigDecimal("30.10"),
                "Lunch", "FOOD", LocalDateTime.parse("2025-01-09T12:00")));
        version = append(id, version, working.renameAccount("Main"));
        version = append(id, version, working.categorizeTransaction("income", "OTHER"));
        TransactionCorrected correction = working.correctTransaction("expense", "correction", "Correction marker");
        version = append(id, version, correction);
        assertEquals(new BigDecimal("70.15"), find(id).balance());
        assertEquals(3, find(id).transactionCount());
        assertEquals(correction.correctedAt().truncatedTo(ChronoUnit.MICROS).toString(),
                find(id).lastActivityAt());
        version = append(id, version, working.recordTransfer("transfer", otherId,
                new BigDecimal("10.00"), "Transfer", LocalDateTime.parse("2025-01-08T09:00")));
        version = append(id, version, working.archiveAccount());

        AccountAggregate replayed = AccountAggregate.forRehydration();
        replayed.rehydrate(eventStore.loadStream(id));
        AccountSummary expected = AccountSummary.from(replayed);
        AccountSummary incremental = find(id);
        assertEquals(8, version);
        assertEquals(expected, incremental);
        assertEquals(new BigDecimal("60.15"), incremental.balance());
        assertEquals(4, incremental.transactionCount());
        assertEquals(expected.lastActivityAt(), incremental.lastActivityAt());
        assertTrue(incremental.archived());
        assertTrue(repository.findAll().stream().noneMatch(summary -> otherId.equals(summary.id())));

        rebuildService.rebuildAll();
        assertEquals(expected, find(id));
        assertEquals(8L, rowVersion(id));
    }

    @Test
    void duplicateDeliveryIsIgnoredButConflictsAndGapsFail() {
        String id = UUID.randomUUID().toString();
        AccountCreated created = created(id);
        RecordedEvent first = eventStore.append(id, 0, List.of(created)).getFirst();
        updater.onEvent(first);
        updater.onEvent(first);
        assertEquals(1L, rowVersion(id));

        AccountCreated conflict = created(id);
        assertThrows(IllegalStateException.class, () -> updater.onEvent(new RecordedEvent(conflict, 1)));
        AccountRenamed secondEvent = new AccountRenamed(UUID.randomUUID(), id, "ACCOUNT", LocalDateTime.now(),
                "Renamed", LocalDateTime.now());
        append(id, 1, secondEvent);
        updater.onEvent(first);
        assertThrows(IllegalStateException.class, () -> updater.onEvent(new RecordedEvent(conflict, 1)));
        AccountRenamed gap = new AccountRenamed(UUID.randomUUID(), id, "ACCOUNT", LocalDateTime.now(),
                "Gap", LocalDateTime.now());
        assertThrows(IllegalStateException.class, () -> updater.onEvent(new RecordedEvent(gap, 4)));
        assertEquals(2L, rowVersion(id));
    }

    @Test
    void explicitRebuildReplaysExistingStreams() {
        String id = UUID.randomUUID().toString();
        AccountCreated created = created(id);
        eventStore.append(id, 0, List.of(created));
        assertTrue(repository.findAll().stream().noneMatch(row -> id.equals(row.id())));

        rebuildService.rebuildAll();

        assertEquals("Checking", find(id).name());
        assertEquals(1L, rowVersion(id));
    }

    @Test
    void transferIntoThisStreamChangesOnlyItsOwnRow() {
        String destination = UUID.randomUUID().toString();
        String source = UUID.randomUUID().toString();
        append(destination, 0, created(destination));
        append(source, 0, created(source));
        TransferRecorded incoming = new TransferRecorded(UUID.randomUUID(), destination, "ACCOUNT",
                LocalDateTime.now(), "incoming", source, destination, new BigDecimal("5.75"),
                "Transfer", LocalDateTime.parse("2025-01-01T09:00"));
        append(destination, 1, incoming);
        assertEquals(new BigDecimal("5.75"), find(destination).balance());
        assertEquals(BigDecimal.ZERO, find(source).balance());
        assertEquals(1L, rowVersion(source));
    }

    @Test
    void unknownEventAndMissingCreationAreRejected() {
        String id = UUID.randomUUID().toString();
        UnknownAccountEvent unknown = new UnknownAccountEvent(UUID.randomUUID(), id, "ACCOUNT", LocalDateTime.now());
        assertThrows(IllegalArgumentException.class, () -> updater.onEvent(new RecordedEvent(unknown, 1)));
        AccountRenamed renamed = new AccountRenamed(UUID.randomUUID(), id, "ACCOUNT", LocalDateTime.now(),
                "No creation", LocalDateTime.now());
        assertThrows(IllegalStateException.class, () -> updater.onEvent(new RecordedEvent(renamed, 1)));
        assertTrue(repository.findAll().stream().noneMatch(row -> id.equals(row.id())));
    }

    private long append(String id, long expectedVersion, Event event) {
        List<RecordedEvent> assigned = eventStore.append(id, expectedVersion, List.of(event));
        assigned.forEach(updater::onEvent);
        return assigned.getFirst().streamVersion();
    }

    private AccountSummary find(String id) {
        return repository.findAll().stream().filter(summary -> id.equals(summary.id())).findFirst().orElseThrow();
    }

    private long rowVersion(String id) {
        return jdbc.queryForObject("SELECT last_stream_version FROM projection_account_summary WHERE account_id = ?::uuid",
                Long.class, id);
    }

    private static AccountCreated created(String id) {
        return new AccountCreated(UUID.randomUUID(), id, "ACCOUNT", LocalDateTime.parse("2025-01-01T08:00"),
                "Checking", "BANK", "VND");
    }

    private record UnknownAccountEvent(UUID eventId, String aggregateId, String aggregateType,
                                       LocalDateTime occurredAt) implements Event {
    }
}

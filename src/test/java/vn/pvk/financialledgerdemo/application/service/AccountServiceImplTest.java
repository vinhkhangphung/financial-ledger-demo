package vn.pvk.financialledgerdemo.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.application.dto.TransactionItem;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.domain.aggregate.TransactionRecord;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.domain.event.AccountRenamed;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.ExpenseRecorded;
import vn.pvk.financialledgerdemo.domain.event.IncomeRecorded;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountId;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountType;
import vn.pvk.financialledgerdemo.domain.valueobject.TransactionId;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.OptimisticConcurrencyException;
import vn.pvk.financialledgerdemo.infrastructure.projection.ProjectionUpdater;
import vn.pvk.financialledgerdemo.infrastructure.projection.AccountSummaryRepository;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountServiceImpl")
class AccountServiceImplTest {

    private static final String AGGREGATE_ID_1 = "550e8400-e29b-41d4-a716-446655440001";
    private static final String AGGREGATE_ID_2 = "550e8400-e29b-41d4-a716-446655440002";
    private static final String CURRENCY = "VND";

    @Mock
    EventStore eventStore;

    @Mock
    ProjectionUpdater projectionUpdater;

    @Mock
    AccountSummaryRepository summaryRepository;

    @BeforeEach
    void assignedPositions() {
        lenient().when(eventStore.append(any(String.class), anyLong(), anyList())).thenAnswer(invocation -> {
            long expected = invocation.getArgument(1);
            List<Event> events = invocation.getArgument(2);
            return IntStream.range(0, events.size())
                    .mapToObj(index -> new RecordedEvent(events.get(index), expected + index + 1))
                    .toList();
        });
    }

    @InjectMocks
    AccountServiceImpl accountService;

    @Nested
    @DisplayName("getAccount")
    class GetAccount {

        @Test
        @DisplayName("loads stream and returns rehydrated aggregate with correct state")
        void returnsRehydratedAggregate() {
            AccountCreated created = accountCreated(AGGREGATE_ID_1, "Checking", "BANK", CURRENCY);
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(created));

            AccountAggregate aggregate = accountService.getAccount(AGGREGATE_ID_1);

            assertEquals(new AccountId(AGGREGATE_ID_1), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(AccountType.BANK, aggregate.getAccountType());
            assertEquals(CURRENCY, aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
            assertEquals(1L, aggregate.getCommittedVersion());
        }

        @Test
        @DisplayName("returns empty aggregate when no events exist for stream")
        void returnsEmptyAggregateForEmptyStream() {
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded());

            AccountAggregate aggregate = accountService.getAccount(AGGREGATE_ID_1);

            assertEquals(0L, aggregate.getCommittedVersion());
        }
    }

    @Nested
    @DisplayName("handle(CreateAccountCommand)")
    class HandleCreateAccount {

        @Test
        @DisplayName("creates account aggregate, appends events with zero expectedVersion, updates projection")
        void createsAccountSuccessfully() {
            CreateAccountCommand command = new CreateAccountCommand("Savings", "BANK", CURRENCY);

            ArgumentCaptor<List<Event>> eventsCaptor = ArgumentCaptor.forClass(List.class);

            accountService.handle(command);

            verify(eventStore).append(any(String.class), eq(0L), eventsCaptor.capture());
            List<Event> capturedEvents = eventsCaptor.getValue();
            assertEquals(1, capturedEvents.size());
            assertInstanceOf(AccountCreated.class, capturedEvents.getFirst());
            AccountCreated event = (AccountCreated) capturedEvents.getFirst();
            assertEquals("Savings", event.name());
            assertEquals("BANK", event.accountType());
            assertEquals(CURRENCY, event.currency());

            verify(projectionUpdater).onEvent(new RecordedEvent(event, 1));
        }

        @Test
        @DisplayName("generates unique aggregate ID for each account")
        void generatesUniqueAggregateId() {
            CreateAccountCommand command = new CreateAccountCommand("AccountA", "CASH", "USD");

            ArgumentCaptor<String> idCaptor = ArgumentCaptor.forClass(String.class);

            accountService.handle(command);

            verify(eventStore).append(idCaptor.capture(), eq(0L), anyList());
            String aggregateId = idCaptor.getValue();
            assertNotNull(aggregateId);
            assertFalse(aggregateId.isBlank());
        }

        @Test
        @DisplayName("calls projection updater once for the single AccountCreated event")
        void callsProjectionUpdater() {
            CreateAccountCommand command = new CreateAccountCommand("Checking", "BANK", CURRENCY);

            accountService.handle(command);

            verify(projectionUpdater, times(1)).onEvent(any(RecordedEvent.class));
        }

        @Test
        @DisplayName("propagates validation error when name is blank")
        void propagatesValidationError() {
            CreateAccountCommand command = new CreateAccountCommand("  ", "BANK", CURRENCY);

            assertThrows(IllegalArgumentException.class, () -> accountService.handle(command));
            verify(eventStore, never()).append(any(), anyLong(), anyList());
            verify(projectionUpdater, never()).onEvent(any());
        }

        @Test
        @DisplayName("propagates validation error when account type is invalid")
        void rejectsInvalidAccountType() {
            CreateAccountCommand command = new CreateAccountCommand("Name", "INVALID", CURRENCY);

            assertThrows(IllegalArgumentException.class, () -> accountService.handle(command));
        }
    }

    @Nested
    @DisplayName("handle(RecordBalanceChangeCommand)")
    class HandleRecordBalanceChange {

        private AccountCreated createdEvent;

        @BeforeEach
        void setUp() {
            createdEvent = accountCreated(AGGREGATE_ID_1, "Checking", "BANK", CURRENCY);
        }

        @Test
        @DisplayName("positive amount routes to recordIncome and produces IncomeRecorded event")
        void positiveAmountRecordsIncome() {
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(createdEvent));

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, new BigDecimal("500.00"), "Salary", "SALARY", LocalDateTime.now());

            ArgumentCaptor<List<Event>> eventsCaptor = ArgumentCaptor.forClass(List.class);

            accountService.handle(command);

            verify(eventStore).append(eq(AGGREGATE_ID_1), eq(1L), eventsCaptor.capture());
            List<Event> events = eventsCaptor.getValue();
            assertEquals(1, events.size());
            assertInstanceOf(IncomeRecorded.class, events.getFirst());
            IncomeRecorded incomeEvent = (IncomeRecorded) events.getFirst();
            assertEquals(new BigDecimal("500.00"), incomeEvent.amount());
            assertEquals("Salary", incomeEvent.description());
            assertEquals("SALARY", incomeEvent.category());

            verify(projectionUpdater).onEvent(new RecordedEvent(incomeEvent, 2));
        }

        @Test
        @DisplayName("negative amount routes to recordExpense and produces ExpenseRecorded event")
        void negativeAmountRecordsExpense() {
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID_1, "tx-001", "500.00", "Deposit", "OTHER", LocalDateTime.now());
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(createdEvent, income));

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, new BigDecimal("-200.00"), "Food", "FOOD", LocalDateTime.now());

            ArgumentCaptor<List<Event>> eventsCaptor = ArgumentCaptor.forClass(List.class);

            accountService.handle(command);

            verify(eventStore).append(eq(AGGREGATE_ID_1), eq(2L), eventsCaptor.capture());
            List<Event> events = eventsCaptor.getValue();
            assertEquals(1, events.size());
            assertInstanceOf(ExpenseRecorded.class, events.getFirst());
            ExpenseRecorded expenseEvent = (ExpenseRecorded) events.getFirst();
            assertEquals(new BigDecimal("200.00"), expenseEvent.amount());
            assertEquals("Food", expenseEvent.description());
            assertEquals("FOOD", expenseEvent.category());

            verify(projectionUpdater).onEvent(new RecordedEvent(expenseEvent, 3));
        }

        @Test
        @DisplayName("zero amount throws IllegalArgumentException")
        void zeroAmountThrowsException() {
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(createdEvent));

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, BigDecimal.ZERO, "Desc", "FOOD", LocalDateTime.now());

            assertThrows(IllegalArgumentException.class, () -> accountService.handle(command));
            verify(eventStore, never()).append(any(), anyLong(), anyList());
        }

        @Test
        @DisplayName("passes the last replayed position as expectedVersion")
        void passesCorrectExpectedVersion() {
            AccountCreated created = accountCreated(AGGREGATE_ID_1, "Checking", "BANK", CURRENCY);
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(created));

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, new BigDecimal("100.00"), "Bonus", "SALARY", LocalDateTime.now());

            accountService.handle(command);

            verify(eventStore).append(eq(AGGREGATE_ID_1), eq(1L), anyList());
        }

        @Test
        @DisplayName("propagates insufficient balance exception from aggregate")
        void propagatesInsufficientBalanceError() {
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(createdEvent));

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, new BigDecimal("-500.00"), "Rent", "RENT", LocalDateTime.now());

            assertThrows(IllegalStateException.class, () -> accountService.handle(command));
            verify(eventStore, never()).append(any(), anyLong(), anyList());
            verify(projectionUpdater, never()).onEvent(any());
        }

        @Test
        @DisplayName("propagates OptimisticConcurrencyException from event store")
        void propagatesOptimisticConcurrencyException() {
            LocalDateTime changedAt = LocalDateTime.now();
            AccountRenamed winningEvent = new AccountRenamed(UUID.randomUUID(), AGGREGATE_ID_1,
                    "ACCOUNT", changedAt, "Winner", changedAt);
            when(eventStore.loadStream(AGGREGATE_ID_1))
                    .thenReturn(recorded(createdEvent), recorded(createdEvent, winningEvent));
            doThrow(new OptimisticConcurrencyException("Version mismatch"))
                    .when(eventStore).append(eq(AGGREGATE_ID_1), eq(1L), anyList());

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, new BigDecimal("100.00"), "Bonus", "SALARY", LocalDateTime.now());

            assertThrows(OptimisticConcurrencyException.class, () -> accountService.handle(command));
            AccountAggregate reloaded = accountService.getAccount(AGGREGATE_ID_1);
            assertEquals("Winner", reloaded.getName());
            assertEquals(2L, reloaded.getCommittedVersion());
            assertEquals(BigDecimal.ZERO, reloaded.getBalance());
            verify(projectionUpdater, never()).onEvent(any());
        }

        @Test
        @DisplayName("propagates archived account error from aggregate")
        void propagatesArchivedAccountError() {
            AccountCreated created = accountCreated(AGGREGATE_ID_1, "Checking", "BANK", CURRENCY);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID_1, "tx-001", "200.00", "Bonus", "SALARY", LocalDateTime.now());
            vn.pvk.financialledgerdemo.domain.event.AccountArchived archived =
                    accountArchived(AGGREGATE_ID_1, LocalDateTime.now());
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(created, income, archived));

            RecordBalanceChangeCommand command = new RecordBalanceChangeCommand(
                    AGGREGATE_ID_1, new BigDecimal("100.00"), "Bonus", "SALARY", LocalDateTime.now());

            assertThrows(IllegalStateException.class, () -> accountService.handle(command));
        }
    }

    @Nested
    @DisplayName("listAccountSummaries")
    class ListAccountSummaries {

        @Test
        @DisplayName("reads summaries directly from the projection")
        void readsProjection() {
            AccountSummary summary = new AccountSummary(AGGREGATE_ID_1, "Checking", "BANK", CURRENCY,
                    BigDecimal.ZERO, 0, null, false);
            when(summaryRepository.findAll()).thenReturn(List.of(summary));

            assertEquals(List.of(summary), accountService.listAccountSummaries());
            verify(eventStore, never()).loadAll();
        }
    }

    @Nested
    @DisplayName("DTO mappings")
    class DtoMappings {

        @Test
        @DisplayName("AccountSummary.from maps all fields correctly")
        void accountSummaryFromAggregate() {
            AccountCreated created = accountCreated(AGGREGATE_ID_1, "Checking", "BANK", CURRENCY);
            when(eventStore.loadStream(AGGREGATE_ID_1)).thenReturn(recorded(created));

            AccountAggregate aggregate = accountService.getAccount(AGGREGATE_ID_1);
            AccountSummary summary = AccountSummary.from(aggregate);

            assertEquals(AGGREGATE_ID_1, summary.id());
            assertEquals("Checking", summary.name());
            assertEquals("BANK", summary.type());
            assertEquals(CURRENCY, summary.currency());
            assertEquals(BigDecimal.ZERO, summary.balance());
            assertEquals(0, summary.transactionCount());
            assertFalse(summary.archived());
        }

        @Test
        @DisplayName("TransactionItem.from maps all fields correctly")
        void transactionItemFromTransactionRecord() {
            TransactionId txId = new TransactionId("tx-001");
            TransactionRecord record = new TransactionRecord(
                    txId, "INCOME", new BigDecimal("500.00"), "Salary",
                    new vn.pvk.financialledgerdemo.domain.valueobject.Category("SALARY"),
                    LocalDateTime.parse("2025-01-15T10:00:00"), "ACTIVE", null);

            TransactionItem item = TransactionItem.from(record);

            assertEquals("tx-001", item.id());
            assertEquals("INCOME", item.type());
            assertEquals(new BigDecimal("500.00"), item.amount());
            assertEquals("Salary", item.description());
            assertEquals("SALARY", item.category());
            assertEquals(LocalDateTime.parse("2025-01-15T10:00:00"), item.occurredAt());
            assertEquals("ACTIVE", item.status());
        }
    }

    // ─── test helpers ──────────────────────────────────────────────────

    private static List<RecordedEvent> recorded(Event... events) {
        return IntStream.range(0, events.length)
                .mapToObj(index -> new RecordedEvent(events[index], index + 1L))
                .toList();
    }

    private static AccountCreated accountCreated(String aggregateId, String name, String type, String currency) {
        return new AccountCreated(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), name, type, currency);
    }

    private static IncomeRecorded incomeRecorded(String aggregateId, String txId, String amount, String desc, String cat, LocalDateTime txAt) {
        return new IncomeRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), txId, new BigDecimal(amount), desc, cat, txAt);
    }

    private static vn.pvk.financialledgerdemo.domain.event.AccountArchived accountArchived(String aggregateId, LocalDateTime archivedAt) {
        return new vn.pvk.financialledgerdemo.domain.event.AccountArchived(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), archivedAt);
    }
}

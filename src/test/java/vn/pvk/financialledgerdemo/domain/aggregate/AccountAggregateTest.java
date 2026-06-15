package vn.pvk.financialledgerdemo.domain.aggregate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import vn.pvk.financialledgerdemo.domain.event.AccountArchived;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.domain.event.AccountRenamed;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.ExpenseRecorded;
import vn.pvk.financialledgerdemo.domain.event.IncomeRecorded;
import vn.pvk.financialledgerdemo.domain.event.TransactionCategorized;
import vn.pvk.financialledgerdemo.domain.event.TransactionCorrected;
import vn.pvk.financialledgerdemo.domain.event.TransferRecorded;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountId;
import vn.pvk.financialledgerdemo.domain.valueobject.Category;
import vn.pvk.financialledgerdemo.domain.valueobject.TransactionId;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("AccountAggregate")
class AccountAggregateTest {

    private static final String AGGREGATE_ID = "550e8400-e29b-41d4-a716-446655440000";
    private static final String ACCOUNT_TYPE_CASH = "CASH";
    private static final String ACCOUNT_TYPE_BANK = "BANK";
    private static final String ACCOUNT_TYPE_CREDIT = "CREDIT";
    private static final String CURRENCY_VND = "VND";
    private static final String TX_1 = "tx-001";
    private static final String TX_2 = "tx-002";
    private static final String TX_3 = "tx-003";
    private static final String TX_4 = "tx-004";

    // ─── factory / creation ───────────────────────────────────────────

    @Nested
    @DisplayName("createAccount")
    class CreateAccount {

        @Test
        @DisplayName("creates aggregate with event applied and correct state")
        void createsAggregateWithCorrectState() {
            AccountAggregate aggregate = AccountAggregate.createAccount(
                    AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND);

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(ACCOUNT_TYPE_BANK, aggregate.getAccountType());
            assertEquals(CURRENCY_VND, aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
            assertEquals(1L, aggregate.getVersion());
            assertTrue(aggregate.getTransactions().isEmpty());
        }

        @Test
        @DisplayName("produces single AccountCreated event in uncommitted list")
        void producesAccountCreatedEvent() {
            AccountAggregate aggregate = AccountAggregate.createAccount(
                    AGGREGATE_ID, "Savings", ACCOUNT_TYPE_BANK, "USD");

            List<Event> events = aggregate.getUncommittedEvents();
            assertEquals(1, events.size());
            assertInstanceOf(AccountCreated.class, events.getFirst());
            AccountCreated event = (AccountCreated) events.getFirst();
            assertEquals(AGGREGATE_ID, event.aggregateId());
            assertEquals("Savings", event.name());
            assertEquals(ACCOUNT_TYPE_BANK, event.accountType());
            assertEquals("USD", event.currency());
        }

        @Test
        @DisplayName("rejects blank name")
        void rejectsBlankName() {
            assertThrows(IllegalArgumentException.class, () ->
                    AccountAggregate.createAccount(AGGREGATE_ID, "  ", ACCOUNT_TYPE_BANK, CURRENCY_VND));
        }

        @Test
        @DisplayName("rejects null name")
        void rejectsNullName() {
            assertThrows(IllegalArgumentException.class, () ->
                    AccountAggregate.createAccount(AGGREGATE_ID, null, ACCOUNT_TYPE_BANK, CURRENCY_VND));
        }

        @Test
        @DisplayName("rejects invalid account type")
        void rejectsInvalidAccountType() {
            assertThrows(IllegalArgumentException.class, () ->
                    AccountAggregate.createAccount(AGGREGATE_ID, "Checking", "INVALID", CURRENCY_VND));
        }

        @Test
        @DisplayName("rejects blank currency")
        void rejectsBlankCurrency() {
            assertThrows(IllegalArgumentException.class, () ->
                    AccountAggregate.createAccount(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, "  "));
        }

        @Test
        @DisplayName("accepts all valid account types")
        void acceptsAllValidAccountTypes() {
            assertDoesNotThrow(() -> AccountAggregate.createAccount(AGGREGATE_ID, "A", ACCOUNT_TYPE_CASH, "USD"));
            assertDoesNotThrow(() -> AccountAggregate.createAccount(AGGREGATE_ID, "B", ACCOUNT_TYPE_BANK, "USD"));
            assertDoesNotThrow(() -> AccountAggregate.createAccount(AGGREGATE_ID, "C", ACCOUNT_TYPE_CREDIT, "USD"));
        }
    }

    // ─── rehydration ──────────────────────────────────────────────────

    @Nested
    @DisplayName("rehydration")
    class Rehydration {

        @Test
        @DisplayName("rehydrates accountId from AccountCreated event — does not regenerate")
        void accountIdComesFromEventStoreNotRegenerated() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Test", ACCOUNT_TYPE_BANK, "USD", 1L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created));

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Test", aggregate.getName());
            assertEquals(1L, aggregate.getVersion());
        }

        @Test
        @DisplayName("rehydrates single AccountCreated event")
        void rehydratesAccountCreated() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created));

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(ACCOUNT_TYPE_BANK, aggregate.getAccountType());
            assertEquals(CURRENCY_VND, aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
        }

        @Test
        @DisplayName("rehydrates AccountCreated + IncomeRecorded → correct balance")
        void rehydratesCreateAndIncome() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", Instant.now(), 2L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, income));

            assertEquals(new BigDecimal("500.00"), aggregate.getBalance());
            assertEquals(1, aggregate.getTransactions().size());
            assertTrue(aggregate.getTransactions().containsKey(new TransactionId(TX_1)));
            assertEquals("INCOME", aggregate.getTransactions().get(new TransactionId(TX_1)).type());
        }

        @Test
        @DisplayName("rehydrates AccountCreated + ExpenseRecorded → correct balance")
        void rehydratesCreateAndExpense() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", Instant.now(), 2L);
            ExpenseRecorded expense = expenseRecorded(AGGREGATE_ID, TX_2, "200.00", "Food", "FOOD", Instant.now(), 3L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, income, expense));

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            assertEquals(2, aggregate.getTransactions().size());
        }

        @Test
        @DisplayName("rehydrates AccountRenamed")
        void rehydratesRename() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Old", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            AccountRenamed renamed = accountRenamed(AGGREGATE_ID, "New", 2L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, renamed));

            assertEquals("New", aggregate.getName());
        }

        @Test
        @DisplayName("rehydrates AccountArchived")
        void rehydratesArchive() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            AccountArchived archived = accountArchived(AGGREGATE_ID, 2L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, archived));

            assertTrue(aggregate.isArchived());
        }

        @Test
        @DisplayName("rehydrates TransactionCategorized")
        void rehydratesCategorize() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", Instant.now(), 2L);
            TransactionCategorized categorized = transactionCategorized(AGGREGATE_ID, TX_1, "BONUS", 3L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, income, categorized));

            assertEquals(new Category("BONUS"), aggregate.getTransactions().get(new TransactionId(TX_1)).category());
        }

        @Test
        @DisplayName("rehydrates TransactionCorrected")
        void rehydratesCorrect() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", Instant.now(), 2L);
            TransactionCorrected corrected = transactionCorrected(AGGREGATE_ID, TX_1, TX_2, "{\"amount\":\"600\"}", 3L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, income, corrected));

            assertEquals("CORRECTED", aggregate.getTransactions().get(new TransactionId(TX_1)).status());
            assertTrue(aggregate.getTransactions().containsKey(new TransactionId(TX_2)));
            TransactionRecord correction = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("CORRECTION", correction.type());
            assertEquals(new TransactionId(TX_1), correction.correctionOf());
        }

        @Test
        @DisplayName("rehydrates TransferRecorded — source side")
        void rehydratesTransferSource() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Deposit", "OTHER", Instant.now(), 2L);
            TransferRecorded transfer = transferRecorded(AGGREGATE_ID, TX_2,
                    AGGREGATE_ID, "dest-account", "200.00", "Transfer out", Instant.now(), 3L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, income, transfer));

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            TransactionRecord record = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("TRANSFER_OUT", record.type());
        }

        @Test
        @DisplayName("rehydrates TransferRecorded — destination side")
        void rehydratesTransferDestination() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Savings", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            TransferRecorded transfer = transferRecorded(AGGREGATE_ID, TX_2,
                    "source-account", AGGREGATE_ID, "200.00", "Transfer in", Instant.now(), 2L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, transfer));

            assertEquals(new BigDecimal("200.00"), aggregate.getBalance());
            TransactionRecord record = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("TRANSFER_IN", record.type());
        }

        @Test
        @DisplayName("rehydrating empty list does not throw and version stays 0")
        void rehydratingEmptyListIsSafe() {
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of());
            assertEquals(0L, aggregate.getVersion());
            assertNull(aggregate.getAccountId());
        }

        @Test
        @DisplayName("version set to highest event version after rehydration")
        void versionMatchesHighestEventVersion() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "100", "d", "FOOD", Instant.now(), 2L);
            ExpenseRecorded expense = expenseRecorded(AGGREGATE_ID, TX_2, "50", "d", "FOOD", Instant.now(), 3L);
            AccountRenamed renamed = accountRenamed(AGGREGATE_ID, "NewName", 4L);

            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created, income, expense, renamed));

            assertEquals(4L, aggregate.getVersion());
        }

        @Test
        @DisplayName("rehydrating null list does not throw")
        void rehydratingNullIsSafe() {
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            assertDoesNotThrow(() -> aggregate.rehydrate(null));
            assertEquals(0L, aggregate.getVersion());
        }

        @Test
        @DisplayName("throws when attempting to create an already-created aggregate via rehydration")
        void throwsOnDuplicateAccountCreated() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            AccountCreated duplicate = accountCreated(AGGREGATE_ID, "Duplicate", ACCOUNT_TYPE_CASH, "USD", 2L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created));

            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(List.of(created, duplicate)));
        }

        @Test
        @DisplayName("throws when TransferRecorded involves neither source nor dest matching this account")
        void throwsOnTransferNotInvolvingThisAccount() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND, 1L);
            TransferRecorded transfer = transferRecorded(AGGREGATE_ID, TX_2,
                    "other-account-1", "other-account-2", "200.00", "Wire", Instant.now(), 2L);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(List.of(created));

            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(List.of(created, transfer)));
        }
    }

    // ─── renameAccount ────────────────────────────────────────────────

    @Nested
    @DisplayName("renameAccount")
    class RenameAccount {

        @Test
        @DisplayName("produces AccountRenamed event and updates state")
        void renamesSuccessfully() {
            AccountAggregate aggregate = newAggregate();
            aggregate.markEventsCommitted();

            aggregate.renameAccount("New Name");
            assertEquals("New Name", aggregate.getName());
            assertEquals(1, aggregate.getUncommittedEvents().size());
            assertInstanceOf(AccountRenamed.class, aggregate.getUncommittedEvents().getFirst());
        }

        @Test
        @DisplayName("rejects blank name")
        void rejectsBlankName() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () -> aggregate.renameAccount("  "));
        }

        @Test
        @DisplayName("rejects same name")
        void rejectsSameName() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () -> aggregate.renameAccount(aggregate.getName()));
        }

        @Test
        @DisplayName("rejects rename on archived account")
        void rejectsRenameOnArchived() {
            AccountAggregate aggregate = newAggregate();
            aggregate.archiveAccount();
            aggregate.markEventsCommitted();

            assertThrows(IllegalStateException.class, () -> aggregate.renameAccount("New"));
        }
    }

    // ─── archiveAccount ───────────────────────────────────────────────

    @Nested
    @DisplayName("archiveAccount")
    class ArchiveAccount {

        @Test
        @DisplayName("produces AccountArchived event and updates state")
        void archivesSuccessfully() {
            AccountAggregate aggregate = newAggregate();
            aggregate.markEventsCommitted();

            aggregate.archiveAccount();
            assertTrue(aggregate.isArchived());
            assertEquals(1, aggregate.getUncommittedEvents().size());
            assertInstanceOf(AccountArchived.class, aggregate.getUncommittedEvents().getFirst());
        }

        @Test
        @DisplayName("rejects archiving an already archived account")
        void rejectsDoubleArchive() {
            AccountAggregate aggregate = newAggregate();
            aggregate.archiveAccount();
            aggregate.markEventsCommitted();

            assertThrows(IllegalStateException.class, () -> aggregate.archiveAccount());
        }
    }

    // ─── recordIncome ─────────────────────────────────────────────────

    @Nested
    @DisplayName("recordIncome")
    class RecordIncome {

        @Test
        @DisplayName("produces IncomeRecorded event, increases balance, adds transaction")
        void recordsIncomeSuccessfully() {
            AccountAggregate aggregate = newAggregate();
            aggregate.markEventsCommitted();

            aggregate.recordIncome(TX_1, new BigDecimal("100.00"), "Salary", "SALARY", Instant.now());

            assertEquals(new BigDecimal("100.00"), aggregate.getBalance());
            assertEquals(1, aggregate.getTransactions().size());
            TransactionRecord tx = aggregate.getTransactions().get(new TransactionId(TX_1));
            assertEquals("INCOME", tx.type());
            assertEquals(new BigDecimal("100.00"), tx.amount());
            assertEquals("Salary", tx.description());
            assertEquals(new Category("SALARY"), tx.category());
            assertEquals("ACTIVE", tx.status());

            List<Event> events = aggregate.getUncommittedEvents();
            assertEquals(1, events.size());
            assertInstanceOf(IncomeRecorded.class, events.getFirst());
        }

        @Test
        @DisplayName("rejects on archived account")
        void rejectsOnArchived() {
            AccountAggregate aggregate = newAggregate();
            aggregate.archiveAccount();
            aggregate.markEventsCommitted();

            assertThrows(IllegalStateException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("100"), "d", "FOOD", Instant.now()));
        }

        @Test
        @DisplayName("rejects amount <= 0")
        void rejectsNonPositiveAmount() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, BigDecimal.ZERO, "d", "FOOD", Instant.now()));
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("-10"), "d", "FOOD", Instant.now()));
        }

        @Test
        @DisplayName("rejects blank description")
        void rejectsBlankDescription() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("10"), "  ", "FOOD", Instant.now()));
        }

        @Test
        @DisplayName("rejects blank category")
        void rejectsBlankCategory() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("10"), "d", "  ", Instant.now()));
        }

        @Test
        @DisplayName("rejects duplicate transaction ID")
        void rejectsDuplicateTransactionId() {
            AccountAggregate aggregate = newAggregate();
            aggregate.recordIncome(TX_1, new BigDecimal("100"), "Salary", "SALARY", Instant.now());

            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("200"), "Bonus", "SALARY", Instant.now()));
        }
    }

    // ─── recordExpense ────────────────────────────────────────────────

    @Nested
    @DisplayName("recordExpense")
    class RecordExpense {

        @Test
        @DisplayName("produces ExpenseRecorded event, decreases balance, adds transaction")
        void recordsExpenseSuccessfully() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            aggregate.recordExpense(TX_2, new BigDecimal("200.00"), "Food", "FOOD", Instant.now());

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            assertEquals(2, aggregate.getTransactions().size());
            TransactionRecord tx = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("EXPENSE", tx.type());
            assertEquals("ACTIVE", tx.status());
        }

        @Test
        @DisplayName("rejects when balance insufficient for non-credit account")
        void rejectsInsufficientBalance() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalStateException.class, () ->
                    aggregate.recordExpense(TX_1, new BigDecimal("10"), "Food", "FOOD", Instant.now()));
        }

        @Test
        @DisplayName("allows expense exceeding balance on credit account")
        void allowsOverspendOnCredit() {
            AccountAggregate aggregate = AccountAggregate.createAccount(
                    AGGREGATE_ID, "CreditCard", ACCOUNT_TYPE_CREDIT, "USD");
            aggregate.markEventsCommitted();

            assertDoesNotThrow(() ->
                    aggregate.recordExpense(TX_1, new BigDecimal("500.00"), "Shopping", "OTHER", Instant.now()));

            assertEquals(new BigDecimal("-500.00"), aggregate.getBalance());
        }
    }

    // ─── recordTransfer ───────────────────────────────────────────────

    @Nested
    @DisplayName("recordTransfer")
    class RecordTransfer {

        @Test
        @DisplayName("produces TransferRecorded event, decreases balance as source")
        void recordsTransferOutSuccessfully() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            aggregate.recordTransfer(TX_2, "dest-account", new BigDecimal("200.00"), "Wire", Instant.now());

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            TransactionRecord tx = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("TRANSFER_OUT", tx.type());
            assertEquals("ACTIVE", tx.status());

            List<Event> events = aggregate.getUncommittedEvents();
            assertEquals(1, events.size());
            TransferRecorded event = (TransferRecorded) events.getFirst();
            assertEquals(AGGREGATE_ID, event.fromAccountId());
            assertEquals("dest-account", event.toAccountId());
        }

        @Test
        @DisplayName("rejects transfer to same account")
        void rejectsSameAccountTransfer() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordTransfer(TX_2, AGGREGATE_ID, new BigDecimal("100"), "Self", Instant.now()));
        }

        @Test
        @DisplayName("rejects on archived account")
        void rejectsOnArchived() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.archiveAccount();
            aggregate.markEventsCommitted();

            assertThrows(IllegalStateException.class, () ->
                    aggregate.recordTransfer(TX_2, "dest", new BigDecimal("100"), "Wire", Instant.now()));
        }
    }

    // ─── categorizeTransaction ────────────────────────────────────────

    @Nested
    @DisplayName("categorizeTransaction")
    class CategorizeTransaction {

        @Test
        @DisplayName("updates category on existing transaction")
        void updatesCategory() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.markEventsCommitted();

            aggregate.categorizeTransaction(TX_1, "BONUS");

            assertEquals(new Category("BONUS"), aggregate.getTransactions().get(new TransactionId(TX_1)).category());
            assertEquals(1, aggregate.getUncommittedEvents().size());
            assertInstanceOf(TransactionCategorized.class, aggregate.getUncommittedEvents().getFirst());
        }

        @Test
        @DisplayName("rejects non-existing transaction")
        void rejectsNonExistingTransaction() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.categorizeTransaction("no-such-tx", "FOOD"));
        }

        @Test
        @DisplayName("rejects same category")
        void rejectsSameCategory() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.markEventsCommitted();
            aggregate.categorizeTransaction(TX_1, "BONUS");
            aggregate.markEventsCommitted();

            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.categorizeTransaction(TX_1, "BONUS"));
        }

        @Test
        @DisplayName("rejects blank category")
        void rejectsBlankCategory() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.categorizeTransaction(TX_1, "  "));
        }
    }

    // ─── correctTransaction ───────────────────────────────────────────

    @Nested
    @DisplayName("correctTransaction")
    class CorrectTransaction {

        @Test
        @DisplayName("corrects transaction, marks original as CORRECTED, adds correction record")
        void correctsTransactionSuccessfully() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.markEventsCommitted();

            aggregate.correctTransaction(TX_1, TX_2, "{\"amount\":\"600.00\"}");

            assertEquals("CORRECTED", aggregate.getTransactions().get(new TransactionId(TX_1)).status());
            TransactionRecord correction = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("CORRECTION", correction.type());
            assertEquals(new TransactionId(TX_1), correction.correctionOf());

            List<Event> events = aggregate.getUncommittedEvents();
            assertEquals(1, events.size());
            assertInstanceOf(TransactionCorrected.class, events.getFirst());
        }

        @Test
        @DisplayName("rejects non-existing original transaction")
        void rejectsNonExistingOriginal() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.correctTransaction("no-such-tx", TX_2, "{}"));
        }

        @Test
        @DisplayName("rejects already corrected transaction")
        void rejectsAlreadyCorrected() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.markEventsCommitted();
            aggregate.correctTransaction(TX_1, TX_2, "{}");
            aggregate.markEventsCommitted();

            assertThrows(IllegalStateException.class, () ->
                    aggregate.correctTransaction(TX_1, TX_3, "{}"));
        }

        @Test
        @DisplayName("rejects duplicate correction transaction ID")
        void rejectsDuplicateCorrectionTxId() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.correctTransaction(TX_1, TX_1, "{}"));
        }
    }

    // ─── uncommitted events lifecycle ─────────────────────────────────

    @Nested
    @DisplayName("uncommitted events lifecycle")
    class UncommittedEvents {

        @Test
        @DisplayName("multiple commands accumulate events in order")
        void multipleCommandsAccumulateEvents() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.markEventsCommitted();

            aggregate.recordIncome(TX_2, new BigDecimal("200"), "Bonus", "SALARY", Instant.now());
            aggregate.recordExpense(TX_3, new BigDecimal("100"), "Food", "FOOD", Instant.now());

            List<Event> events = aggregate.getUncommittedEvents();
            assertEquals(2, events.size());
            assertInstanceOf(IncomeRecorded.class, events.get(0));
            assertInstanceOf(ExpenseRecorded.class, events.get(1));
        }

        @Test
        @DisplayName("markEventsCommitted clears uncommitted list but preserves state")
        void markEventsCommittedClearsList() {
            AccountAggregate aggregate = newAggregate();
            aggregate.markEventsCommitted();
            aggregate.renameAccount("Renamed");
            assertEquals(1, aggregate.getUncommittedEvents().size());

            aggregate.markEventsCommitted();
            assertTrue(aggregate.getUncommittedEvents().isEmpty());
            assertEquals("Renamed", aggregate.getName());
        }

        @Test
        @DisplayName("getUncommittedEvents returns defensive copy")
        void returnsDefensiveCopy() {
            AccountAggregate aggregate = newAggregate();
            List<Event> events = aggregate.getUncommittedEvents();
            assertEquals(1, events.size());
            assertThrows(UnsupportedOperationException.class, () -> events.clear());
        }
    }

    // ─── version tracking ─────────────────────────────────────────────

    @Nested
    @DisplayName("version tracking")
    class VersionTracking {

        @Test
        @DisplayName("version starts at 1 after createAccount")
        void versionAfterCreate() {
            AccountAggregate aggregate = AccountAggregate.createAccount(
                    AGGREGATE_ID, "Test", ACCOUNT_TYPE_BANK, CURRENCY_VND);
            assertEquals(1L, aggregate.getVersion());
        }

        @Test
        @DisplayName("version increments with each command after creation")
        void versionIncrementsWithCommands() {
            AccountAggregate aggregate = AccountAggregate.createAccount(
                    AGGREGATE_ID, "Test", ACCOUNT_TYPE_BANK, CURRENCY_VND);
            assertEquals(1L, aggregate.getVersion());

            aggregate.recordIncome(TX_1, new BigDecimal("500"), "Salary", "SALARY", Instant.now());
            assertEquals(2L, aggregate.getVersion());

            aggregate.renameAccount("Renamed");
            assertEquals(3L, aggregate.getVersion());
        }
    }

    // ─── accessors ────────────────────────────────────────────────────

    @Nested
    @DisplayName("accessors")
    class Accessors {

        @Test
        @DisplayName("getTransactions returns defensive copy")
        void getTransactionsReturnsDefensiveCopy() {
            AccountAggregate aggregate = newAggregate();
            aggregate.markEventsCommitted();
            aggregate.recordIncome(TX_1, new BigDecimal("100"), "Test", "OTHER", Instant.now());

            var copy = aggregate.getTransactions();
            copy.clear();
            assertFalse(aggregate.getTransactions().isEmpty());
        }

        @Test
        @DisplayName("all accessors return correct values on fresh aggregate")
        void accessorsOnFreshAggregate() {
            AccountAggregate aggregate = AccountAggregate.createAccount(
                    AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, "USD");

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(ACCOUNT_TYPE_BANK, aggregate.getAccountType());
            assertEquals("USD", aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
        }
    }

    // ─── helpers ──────────────────────────────────────────────────────

    private static AccountAggregate newAggregate() {
        return AccountAggregate.createAccount(AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND);
    }

    private AccountAggregate newAggregateWithBalance(String initialIncome) {
        AccountAggregate aggregate = AccountAggregate.createAccount(
                AGGREGATE_ID, "Checking", ACCOUNT_TYPE_BANK, CURRENCY_VND);
        aggregate.recordIncome(TX_1, new BigDecimal(initialIncome), "Initial", "OTHER", Instant.now());
        aggregate.markEventsCommitted();
        return aggregate;
    }

    private static AccountCreated accountCreated(String aggregateId, String name, String type, String currency, Long version) {
        return new AccountCreated(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), name, type, currency, version);
    }

    private static AccountRenamed accountRenamed(String aggregateId, String newName, Long version) {
        return new AccountRenamed(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), newName, Instant.now(), version);
    }

    private static AccountArchived accountArchived(String aggregateId, Long version) {
        return new AccountArchived(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), Instant.now(), version);
    }

    private static IncomeRecorded incomeRecorded(String aggregateId, String txId, String amount, String desc, String cat, Instant txAt, Long version) {
        return new IncomeRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), txId, new BigDecimal(amount), desc, cat, txAt, version);
    }

    private static ExpenseRecorded expenseRecorded(String aggregateId, String txId, String amount, String desc, String cat, Instant txAt, Long version) {
        return new ExpenseRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), txId, new BigDecimal(amount), desc, cat, txAt, version);
    }

    private static TransferRecorded transferRecorded(String aggregateId, String txId, String fromId, String toId, String amount, String desc, Instant txAt, Long version) {
        return new TransferRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), txId, fromId, toId, new BigDecimal(amount), desc, txAt, version);
    }

    private static TransactionCategorized transactionCategorized(String aggregateId, String txId, String category, Long version) {
        return new TransactionCategorized(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), txId, category, Instant.now(), version);
    }

    private static TransactionCorrected transactionCorrected(String aggregateId, String origTxId, String corrTxId, String fields, Long version) {
        return new TransactionCorrected(UUID.randomUUID(), aggregateId, "ACCOUNT", null, Instant.now(), origTxId, corrTxId, fields, Instant.now(), version);
    }
}

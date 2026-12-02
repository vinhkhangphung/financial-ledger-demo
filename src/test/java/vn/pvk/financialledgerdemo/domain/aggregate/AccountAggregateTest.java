package vn.pvk.financialledgerdemo.domain.aggregate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import vn.pvk.financialledgerdemo.domain.event.AccountArchived;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.domain.event.AccountRenamed;
import vn.pvk.financialledgerdemo.domain.event.AutoDiscoveredEvent;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.ExpenseRecorded;
import vn.pvk.financialledgerdemo.domain.event.IncomeRecorded;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;
import vn.pvk.financialledgerdemo.domain.event.TransactionCategorized;
import vn.pvk.financialledgerdemo.domain.event.TransactionCorrected;
import vn.pvk.financialledgerdemo.domain.event.TransferRecorded;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountId;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountType;
import vn.pvk.financialledgerdemo.domain.valueobject.Category;
import vn.pvk.financialledgerdemo.domain.valueobject.TransactionId;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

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
    private static final String CURRENCY_VND = "VND";
    private static final String TX_1 = "tx-001";
    private static final String TX_2 = "tx-002";
    private static final String TX_3 = "tx-003";
    private static final String TX_4 = "tx-004";

    @Nested
    @DisplayName("createAccount")
    class CreateAccount {

        @Test
        @DisplayName("creates aggregate with event applied and correct state")
        void createsAggregateWithCorrectState() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            aggregate.createAccount(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(AccountType.BANK, aggregate.getAccountType());
            assertEquals(CURRENCY_VND, aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
            assertEquals(0L, aggregate.getCommittedVersion());
            assertTrue(aggregate.getTransactions().isEmpty());
        }

        @Test
        @DisplayName("returns AccountCreated event with correct fields")
        void producesAccountCreatedEvent() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            AccountCreated event = aggregate.createAccount(
                    AGGREGATE_ID, "Savings", "BANK", "USD");

            assertInstanceOf(AccountCreated.class, event);
            assertEquals(AGGREGATE_ID, event.aggregateId());
            assertEquals("Savings", event.name());
            assertEquals("BANK", event.accountType());
            assertEquals("USD", event.currency());
        }

        @Test
        @DisplayName("rejects blank name")
        void rejectsBlankName() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.createAccount(AGGREGATE_ID, "  ", "BANK", CURRENCY_VND));
        }

        @Test
        @DisplayName("rejects null name")
        void rejectsNullName() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.createAccount(AGGREGATE_ID, null, "BANK", CURRENCY_VND));
        }

        @Test
        @DisplayName("rejects invalid account type")
        void rejectsInvalidAccountType() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.createAccount(AGGREGATE_ID, "Checking", "INVALID", CURRENCY_VND));
        }

        @Test
        @DisplayName("rejects blank currency")
        void rejectsBlankCurrency() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.createAccount(AGGREGATE_ID, "Checking", "BANK", "  "));
        }

        @Test
        @DisplayName("accepts all valid account types")
        void acceptsAllValidAccountTypes() {
            assertDoesNotThrow(() -> {
                AccountAggregate a = AccountAggregate.forCreation();
                a.createAccount(AGGREGATE_ID, "A", "CASH", "USD");
            });
            assertDoesNotThrow(() -> {
                AccountAggregate a = AccountAggregate.forCreation();
                a.createAccount(AGGREGATE_ID, "B", "BANK", "USD");
            });
            assertDoesNotThrow(() -> {
                AccountAggregate a = AccountAggregate.forCreation();
                a.createAccount(AGGREGATE_ID, "C", "CREDIT", "USD");
            });
        }

        @Test
        @DisplayName("rejects creating account twice on same aggregate")
        void rejectsDoubleCreate() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            aggregate.createAccount(AGGREGATE_ID, "First", "BANK", "USD");
            assertThrows(IllegalStateException.class, () ->
                    aggregate.createAccount(AGGREGATE_ID, "Second", "CASH", "USD"));
        }
    }

    @Nested
    @DisplayName("rehydration")
    class Rehydration {

        @Test
        @DisplayName("rehydrates accountId from AccountCreated event — does not regenerate")
        void accountIdComesFromEventStoreNotRegenerated() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Test", "BANK", "USD");
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created));

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Test", aggregate.getName());
            assertEquals(1L, aggregate.getCommittedVersion());
        }

        @Test
        @DisplayName("rehydrates single AccountCreated event")
        void rehydratesAccountCreated() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created));

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(AccountType.BANK, aggregate.getAccountType());
            assertEquals(CURRENCY_VND, aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
        }

        @Test
        @DisplayName("rehydrates AccountCreated + IncomeRecorded -> correct balance")
        void rehydratesCreateAndIncome() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", LocalDateTime.now());
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, income));

            assertEquals(new BigDecimal("500.00"), aggregate.getBalance());
            assertEquals(1, aggregate.getTransactions().size());
            assertTrue(aggregate.getTransactions().containsKey(new TransactionId(TX_1)));
            assertEquals("INCOME", aggregate.getTransactions().get(new TransactionId(TX_1)).type());
        }

        @Test
        @DisplayName("rehydrates AccountCreated + ExpenseRecorded -> correct balance")
        void rehydratesCreateAndExpense() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", LocalDateTime.now());
            ExpenseRecorded expense = expenseRecorded(AGGREGATE_ID, TX_2, "200.00", "Food", "FOOD", LocalDateTime.now());
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, income, expense));

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            assertEquals(2, aggregate.getTransactions().size());
        }

        @Test
        @DisplayName("rehydrates AccountRenamed")
        void rehydratesRename() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Old", "BANK", CURRENCY_VND);
            AccountRenamed renamed = accountRenamed(AGGREGATE_ID, "New");
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, renamed));

            assertEquals("New", aggregate.getName());
        }

        @Test
        @DisplayName("rehydrates AccountArchived")
        void rehydratesArchive() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            AccountArchived archived = accountArchived(AGGREGATE_ID);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, archived));

            assertTrue(aggregate.isArchived());
        }

        @Test
        @DisplayName("rehydrates TransactionCategorized")
        void rehydratesCategorize() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", LocalDateTime.now());
            TransactionCategorized categorized = transactionCategorized(AGGREGATE_ID, TX_1, "BONUS");
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, income, categorized));

            assertEquals(new Category("BONUS"), aggregate.getTransactions().get(new TransactionId(TX_1)).category());
        }

        @Test
        @DisplayName("rehydrates TransactionCorrected")
        void rehydratesCorrect() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Salary", "SALARY", LocalDateTime.now());
            TransactionCorrected corrected = transactionCorrected(AGGREGATE_ID, TX_1, TX_2, "{\"amount\":\"600\"}");
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, income, corrected));

            assertEquals("CORRECTED", aggregate.getTransactions().get(new TransactionId(TX_1)).status());
            assertTrue(aggregate.getTransactions().containsKey(new TransactionId(TX_2)));
            TransactionRecord correction = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("CORRECTION", correction.type());
            assertEquals(new TransactionId(TX_1), correction.correctionOf());
        }

        @Test
        @DisplayName("rehydrates TransferRecorded — source side")
        void rehydratesTransferSource() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "500.00", "Deposit", "OTHER", LocalDateTime.now());
            TransferRecorded transfer = transferRecorded(AGGREGATE_ID, TX_2,
                    AGGREGATE_ID, "dest-account", "200.00", "Transfer out", LocalDateTime.now());
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, income, transfer));

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            TransactionRecord record = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("TRANSFER_OUT", record.type());
        }

        @Test
        @DisplayName("rehydrates TransferRecorded — destination side")
        void rehydratesTransferDestination() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Savings", "BANK", CURRENCY_VND);
            TransferRecorded transfer = transferRecorded(AGGREGATE_ID, TX_2,
                    "source-account", AGGREGATE_ID, "200.00", "Transfer in", LocalDateTime.now());
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, transfer));

            assertEquals(new BigDecimal("200.00"), aggregate.getBalance());
            TransactionRecord record = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("TRANSFER_IN", record.type());
        }

        @Test
        @DisplayName("rehydrating empty list does not throw and version stays 0")
        void rehydratingEmptyListIsSafe() {
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded());
            assertEquals(0L, aggregate.getCommittedVersion());
            assertNull(aggregate.getAccountId());
        }

        @Test
        @DisplayName("version set to count of replayed events after rehydration")
        void versionMatchesHighestEventVersion() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "100", "d", "FOOD", LocalDateTime.now());
            ExpenseRecorded expense = expenseRecorded(AGGREGATE_ID, TX_2, "50", "d", "FOOD", LocalDateTime.now());
            AccountRenamed renamed = accountRenamed(AGGREGATE_ID, "NewName");

            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created, income, expense, renamed));

            assertEquals(4L, aggregate.getCommittedVersion());
        }

        @Test
        @DisplayName("rehydrating null list does not throw")
        void rehydratingNullIsSafe() {
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            assertDoesNotThrow(() -> aggregate.rehydrate(null));
            assertEquals(0L, aggregate.getCommittedVersion());
        }

        @Test
        @DisplayName("throws when attempting to create an already-created aggregate via rehydration")
        void throwsOnDuplicateAccountCreated() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            AccountCreated duplicate = accountCreated(AGGREGATE_ID, "Duplicate", "CASH", "USD");
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(recorded(created, duplicate)));
        }

        @Test
        @DisplayName("throws when TransferRecorded involves neither source nor dest matching this account")
        void throwsOnTransferNotInvolvingThisAccount() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            TransferRecorded transfer = transferRecorded(AGGREGATE_ID, TX_2,
                    "other-account-1", "other-account-2", "200.00", "Wire", LocalDateTime.now());
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(recorded(created, transfer)));
        }

        @Test
        void rejectsMissingOrReorderedStreamVersionsBeforeMutation() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            AccountRenamed renamed = accountRenamed(AGGREGATE_ID, "New");
            AccountAggregate missingVersion = AccountAggregate.forRehydration();
            AccountAggregate reordered = AccountAggregate.forRehydration();

            assertThrows(IllegalStateException.class, () -> missingVersion.rehydrate(List.of(
                    new RecordedEvent(created, 1), new RecordedEvent(renamed, 3))));
            assertThrows(IllegalStateException.class, () -> reordered.rehydrate(List.of(
                    new RecordedEvent(created, 2), new RecordedEvent(renamed, 1))));
            assertNull(missingVersion.getAccountId());
            assertEquals(0L, missingVersion.getCommittedVersion());
            assertNull(reordered.getAccountId());
        }

        @Test
        void rejectsMixedAggregateIdsBeforeMutation() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            AccountRenamed renamed = accountRenamed("another-account", "New");
            AccountAggregate aggregate = AccountAggregate.forRehydration();

            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(recorded(created, renamed)));
            assertNull(aggregate.getAccountId());
        }

        @Test
        void rejectsUnknownEventAndEventBeforeCreation() {
            AccountAggregate unknown = AccountAggregate.forRehydration();
            AccountAggregate noCreation = AccountAggregate.forRehydration();
            Event other = new AutoDiscoveredEvent(UUID.randomUUID(), AGGREGATE_ID, "ACCOUNT", LocalDateTime.now());

            assertThrows(IllegalStateException.class, () -> unknown.rehydrate(recorded(other)));
            assertThrows(IllegalStateException.class, () -> noCreation.rehydrate(
                    recorded(accountRenamed(AGGREGATE_ID, "New"))));
        }

        @Test
        void replayUsesCorrectionTimestampAndProducesIdenticalState() {
            LocalDateTime correctedAt = LocalDateTime.parse("2025-02-03T04:05:06");
            AccountCreated created = accountCreated(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
            IncomeRecorded income = incomeRecorded(AGGREGATE_ID, TX_1, "100", "Salary", "SALARY", correctedAt);
            TransactionCorrected corrected = new TransactionCorrected(
                    UUID.randomUUID(), AGGREGATE_ID, "ACCOUNT", correctedAt,
                    TX_1, TX_2, "{\"amount\":\"120\"}", correctedAt);
            List<RecordedEvent> stream = recorded(created, income, corrected);
            AccountAggregate first = AccountAggregate.forRehydration();
            AccountAggregate second = AccountAggregate.forRehydration();

            first.rehydrate(stream);
            second.rehydrate(stream);

            assertEquals(correctedAt, first.getTransactions().get(new TransactionId(TX_2)).occurredAt());
            assertEquals(first.getTransactions(), second.getTransactions());
            assertEquals(first.getBalance(), second.getBalance());
            assertEquals(3L, first.getCommittedVersion());
        }
    }

    @Nested
    @DisplayName("renameAccount")
    class RenameAccount {

        @Test
        @DisplayName("produces AccountRenamed event and updates state")
        void renamesSuccessfully() {
            AccountAggregate aggregate = newAggregate();

            AccountRenamed event = aggregate.renameAccount("New Name");
            assertEquals("New Name", aggregate.getName());
            assertInstanceOf(AccountRenamed.class, event);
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

            assertThrows(IllegalStateException.class, () -> aggregate.renameAccount("New"));
        }
    }

    @Nested
    @DisplayName("archiveAccount")
    class ArchiveAccount {

        @Test
        @DisplayName("produces AccountArchived event and updates state")
        void archivesSuccessfully() {
            AccountAggregate aggregate = newAggregate();

            AccountArchived event = aggregate.archiveAccount();
            assertTrue(aggregate.isArchived());
            assertInstanceOf(AccountArchived.class, event);
        }

        @Test
        @DisplayName("rejects archiving an already archived account")
        void rejectsDoubleArchive() {
            AccountAggregate aggregate = newAggregate();
            aggregate.archiveAccount();

            assertThrows(IllegalStateException.class, () -> aggregate.archiveAccount());
        }
    }

    @Nested
    @DisplayName("recordIncome")
    class RecordIncome {

        @Test
        @DisplayName("produces IncomeRecorded event, increases balance, adds transaction")
        void recordsIncomeSuccessfully() {
            AccountAggregate aggregate = newAggregate();

            IncomeRecorded event = aggregate.recordIncome(TX_1, new BigDecimal("100.00"), "Salary", "SALARY", LocalDateTime.now());

            assertEquals(new BigDecimal("100.00"), aggregate.getBalance());
            assertEquals(1, aggregate.getTransactions().size());
            TransactionRecord tx = aggregate.getTransactions().get(new TransactionId(TX_1));
            assertEquals("INCOME", tx.type());
            assertEquals(new BigDecimal("100.00"), tx.amount());
            assertEquals("Salary", tx.description());
            assertEquals(new Category("SALARY"), tx.category());
            assertEquals("ACTIVE", tx.status());

            assertInstanceOf(IncomeRecorded.class, event);
        }

        @Test
        @DisplayName("rejects on archived account")
        void rejectsOnArchived() {
            AccountAggregate aggregate = newAggregate();
            aggregate.archiveAccount();

            assertThrows(IllegalStateException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("100"), "d", "FOOD", LocalDateTime.now()));
        }

        @Test
        @DisplayName("rejects amount <= 0")
        void rejectsNonPositiveAmount() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, BigDecimal.ZERO, "d", "FOOD", LocalDateTime.now()));
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("-10"), "d", "FOOD", LocalDateTime.now()));
        }

        @Test
        @DisplayName("rejects blank description")
        void rejectsBlankDescription() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("10"), "  ", "FOOD", LocalDateTime.now()));
        }

        @Test
        @DisplayName("rejects blank category")
        void rejectsBlankCategory() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("10"), "d", "  ", LocalDateTime.now()));
        }

        @Test
        @DisplayName("rejects duplicate transaction ID")
        void rejectsDuplicateTransactionId() {
            AccountAggregate aggregate = newAggregate();
            aggregate.recordIncome(TX_1, new BigDecimal("100"), "Salary", "SALARY", LocalDateTime.now());

            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordIncome(TX_1, new BigDecimal("200"), "Bonus", "SALARY", LocalDateTime.now()));
        }
    }

    @Nested
    @DisplayName("recordExpense")
    class RecordExpense {

        @Test
        @DisplayName("produces ExpenseRecorded event, decreases balance, adds transaction")
        void recordsExpenseSuccessfully() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            ExpenseRecorded event = aggregate.recordExpense(TX_2, new BigDecimal("200.00"), "Food", "FOOD", LocalDateTime.now());

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            assertEquals(2, aggregate.getTransactions().size());
            TransactionRecord tx = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("EXPENSE", tx.type());
            assertEquals("ACTIVE", tx.status());

            assertInstanceOf(ExpenseRecorded.class, event);
            assertEquals(new BigDecimal("200.00"), event.amount());
        }

        @Test
        @DisplayName("rejects when balance insufficient for non-credit account")
        void rejectsInsufficientBalance() {
            AccountAggregate aggregate = newAggregate();
            assertThrows(IllegalStateException.class, () ->
                    aggregate.recordExpense(TX_1, new BigDecimal("10"), "Food", "FOOD", LocalDateTime.now()));
        }

        @Test
        @DisplayName("allows expense exceeding balance on credit account")
        void allowsOverspendOnCredit() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            aggregate.createAccount(AGGREGATE_ID, "CreditCard", "CREDIT", "USD");

            assertDoesNotThrow(() ->
                    aggregate.recordExpense(TX_1, new BigDecimal("500.00"), "Shopping", "OTHER", LocalDateTime.now()));

            assertEquals(new BigDecimal("-500.00"), aggregate.getBalance());
        }
    }

    @Nested
    @DisplayName("recordTransfer")
    class RecordTransfer {

        @Test
        @DisplayName("produces TransferRecorded event, decreases balance as source")
        void recordsTransferOutSuccessfully() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            TransferRecorded event = aggregate.recordTransfer(TX_2, "dest-account", new BigDecimal("200.00"), "Wire", LocalDateTime.now());

            assertEquals(new BigDecimal("300.00"), aggregate.getBalance());
            TransactionRecord tx = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("TRANSFER_OUT", tx.type());
            assertEquals("ACTIVE", tx.status());

            assertEquals(AGGREGATE_ID, event.fromAccountId());
            assertEquals("dest-account", event.toAccountId());
        }

        @Test
        @DisplayName("rejects transfer to same account")
        void rejectsSameAccountTransfer() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            assertThrows(IllegalArgumentException.class, () ->
                    aggregate.recordTransfer(TX_2, AGGREGATE_ID, new BigDecimal("100"), "Self", LocalDateTime.now()));
        }

        @Test
        @DisplayName("rejects on archived account")
        void rejectsOnArchived() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");
            aggregate.archiveAccount();

            assertThrows(IllegalStateException.class, () ->
                    aggregate.recordTransfer(TX_2, "dest", new BigDecimal("100"), "Wire", LocalDateTime.now()));
        }
    }

    @Nested
    @DisplayName("categorizeTransaction")
    class CategorizeTransaction {

        @Test
        @DisplayName("updates category on existing transaction")
        void updatesCategory() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            TransactionCategorized event = aggregate.categorizeTransaction(TX_1, "BONUS");

            assertEquals(new Category("BONUS"), aggregate.getTransactions().get(new TransactionId(TX_1)).category());
            assertInstanceOf(TransactionCategorized.class, event);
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
            aggregate.categorizeTransaction(TX_1, "BONUS");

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

    @Nested
    @DisplayName("correctTransaction")
    class CorrectTransaction {

        @Test
        @DisplayName("corrects transaction, marks original as CORRECTED, adds correction record")
        void correctsTransactionSuccessfully() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            TransactionCorrected event = aggregate.correctTransaction(TX_1, TX_2, "{\"amount\":\"600.00\"}");

            assertEquals("CORRECTED", aggregate.getTransactions().get(new TransactionId(TX_1)).status());
            TransactionRecord correction = aggregate.getTransactions().get(new TransactionId(TX_2));
            assertEquals("CORRECTION", correction.type());
            assertEquals(new TransactionId(TX_1), correction.correctionOf());

            assertInstanceOf(TransactionCorrected.class, event);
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
            aggregate.correctTransaction(TX_1, TX_2, "{}");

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

    @Nested
    @DisplayName("command chaining")
    class CommandChaining {

        @Test
        @DisplayName("multiple commands produce correct events in sequence")
        void multipleCommandsProduceEventsInSequence() {
            AccountAggregate aggregate = newAggregateWithBalance("500.00");

            IncomeRecorded income = aggregate.recordIncome(TX_2, new BigDecimal("200"), "Bonus", "SALARY", LocalDateTime.now());
            assertInstanceOf(IncomeRecorded.class, income);

            ExpenseRecorded expense = aggregate.recordExpense(TX_3, new BigDecimal("100"), "Food", "FOOD", LocalDateTime.now());
            assertInstanceOf(ExpenseRecorded.class, expense);

            assertEquals(new BigDecimal("600.00"), aggregate.getBalance());
        }

        @Test
        @DisplayName("state persists across multiple commands without markEventsCommitted")
        void statePersistsAcrossCommands() {
            AccountAggregate aggregate = newAggregate();

            AccountRenamed renamed = aggregate.renameAccount("Renamed");
            assertInstanceOf(AccountRenamed.class, renamed);
            assertEquals("Renamed", aggregate.getName());

            IncomeRecorded income = aggregate.recordIncome(TX_1, new BigDecimal("100"), "Salary", "SALARY", LocalDateTime.now());
            assertInstanceOf(IncomeRecorded.class, income);
            assertEquals(0, aggregate.getBalance().compareTo(new BigDecimal("100")));
            assertEquals("Renamed", aggregate.getName());
        }
    }

    @Nested
    @DisplayName("committed version tracking")
    class VersionTracking {

        @Test
        @DisplayName("new account retains committed version 0 while its working state changes")
        void committedVersionAfterCreate() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            aggregate.createAccount(AGGREGATE_ID, "Test", "BANK", CURRENCY_VND);
            assertEquals(0L, aggregate.getCommittedVersion());
            assertEquals("Test", aggregate.getName());
        }

        @Test
        @DisplayName("commands leave the last replayed stream position unchanged")
        void commandsDoNotAdvanceCommittedVersion() {
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(accountCreated(AGGREGATE_ID, "Test", "BANK", CURRENCY_VND)));
            assertEquals(1L, aggregate.getCommittedVersion());

            aggregate.recordIncome(TX_1, new BigDecimal("500"), "Salary", "SALARY", LocalDateTime.now());
            assertEquals(1L, aggregate.getCommittedVersion());
            assertEquals(0, aggregate.getBalance().compareTo(new BigDecimal("500")));

            aggregate.renameAccount("Renamed");
            assertEquals(1L, aggregate.getCommittedVersion());
            assertEquals("Renamed", aggregate.getName());
        }

        @Test
        @DisplayName("an aggregate changed by a command cannot be replayed")
        void replayRejectsAggregateWithTentativeState() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Test", "BANK", CURRENCY_VND);
            AccountAggregate aggregate = AccountAggregate.forCreation();
            aggregate.createAccount(AGGREGATE_ID, "Test", "BANK", CURRENCY_VND);

            assertEquals(0L, aggregate.getCommittedVersion());
            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(recorded(created)));
            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(List.of()));
        }

        @Test
        @DisplayName("an aggregate already replayed cannot be replayed again")
        void replayRejectsReplayedAggregate() {
            AccountCreated created = accountCreated(AGGREGATE_ID, "Test", "BANK", CURRENCY_VND);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(recorded(created));

            assertThrows(IllegalStateException.class, () -> aggregate.rehydrate(recorded(created)));
            assertEquals(1L, aggregate.getCommittedVersion());
        }
    }

    @Nested
    @DisplayName("accessors")
    class Accessors {

        @Test
        @DisplayName("getTransactions returns defensive copy")
        void getTransactionsReturnsDefensiveCopy() {
            AccountAggregate aggregate = newAggregate();
            aggregate.recordIncome(TX_1, new BigDecimal("100"), "Test", "OTHER", LocalDateTime.now());

            var copy = aggregate.getTransactions();
            copy.clear();
            assertFalse(aggregate.getTransactions().isEmpty());
        }

        @Test
        @DisplayName("all accessors return correct values on fresh aggregate")
        void accessorsOnFreshAggregate() {
            AccountAggregate aggregate = AccountAggregate.forCreation();
            aggregate.createAccount(AGGREGATE_ID, "Checking", "BANK", "USD");

            assertEquals(new AccountId(AGGREGATE_ID), aggregate.getAccountId());
            assertEquals("Checking", aggregate.getName());
            assertEquals(AccountType.BANK, aggregate.getAccountType());
            assertEquals("USD", aggregate.getCurrency());
            assertEquals(BigDecimal.ZERO, aggregate.getBalance());
            assertFalse(aggregate.isArchived());
        }
    }

    // ─── helpers ──────────────────────────────────────────────────────

    private static List<RecordedEvent> recorded(Event... events) {
        return IntStream.range(0, events.length)
                .mapToObj(index -> new RecordedEvent(events[index], index + 1L))
                .toList();
    }

    private static AccountAggregate newAggregate() {
        AccountAggregate aggregate = AccountAggregate.forCreation();
        aggregate.createAccount(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
        return aggregate;
    }

    private AccountAggregate newAggregateWithBalance(String initialIncome) {
        AccountAggregate aggregate = AccountAggregate.forCreation();
        aggregate.createAccount(AGGREGATE_ID, "Checking", "BANK", CURRENCY_VND);
        aggregate.recordIncome(TX_1, new BigDecimal(initialIncome), "Initial", "OTHER", LocalDateTime.now());
        return aggregate;
    }

    private static AccountCreated accountCreated(String aggregateId, String name, String type, String currency) {
        return new AccountCreated(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), name, type, currency);
    }

    private static AccountRenamed accountRenamed(String aggregateId, String newName) {
        return new AccountRenamed(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), newName, LocalDateTime.now());
    }

    private static AccountArchived accountArchived(String aggregateId) {
        return new AccountArchived(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), LocalDateTime.now());
    }

    private static IncomeRecorded incomeRecorded(String aggregateId, String txId, String amount, String desc, String cat, LocalDateTime txAt) {
        return new IncomeRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), txId, new BigDecimal(amount), desc, cat, txAt);
    }

    private static ExpenseRecorded expenseRecorded(String aggregateId, String txId, String amount, String desc, String cat, LocalDateTime txAt) {
        return new ExpenseRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), txId, new BigDecimal(amount), desc, cat, txAt);
    }

    private static TransferRecorded transferRecorded(String aggregateId, String txId, String fromId, String toId, String amount, String desc, LocalDateTime txAt) {
        return new TransferRecorded(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), txId, fromId, toId, new BigDecimal(amount), desc, txAt);
    }

    private static TransactionCategorized transactionCategorized(String aggregateId, String txId, String category) {
        return new TransactionCategorized(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), txId, category, LocalDateTime.now());
    }

    private static TransactionCorrected transactionCorrected(String aggregateId, String origTxId, String corrTxId, String fields) {
        return new TransactionCorrected(UUID.randomUUID(), aggregateId, "ACCOUNT", LocalDateTime.now(), origTxId, corrTxId, fields, LocalDateTime.now());
    }
}

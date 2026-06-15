package vn.pvk.financialledgerdemo.domain.aggregate;

import lombok.Getter;
import vn.pvk.financialledgerdemo.domain.aggregate.eventhandler.EventHandlerRegistry;
import vn.pvk.financialledgerdemo.domain.event.AccountArchived;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.domain.event.AccountRenamed;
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
import java.util.LinkedHashMap;
import java.util.UUID;

@Getter
public final class AccountAggregate extends BaseAggregate {

    private static final String AGGREGATE_TYPE = "ACCOUNT";
    private static final String ACCOUNT_TYPE_CASH = "CASH";
    private static final String ACCOUNT_TYPE_BANK = "BANK";
    private static final String ACCOUNT_TYPE_CREDIT = "CREDIT";

    AccountId accountId;
    String name;
    String accountType;
    String currency;
    boolean archived;
    BigDecimal balance;
    LinkedHashMap<TransactionId, TransactionRecord> transactions;

    private AccountAggregate() {
    }

    static AccountAggregate forRehydration() {
        return new AccountAggregate();
    }

    public static AccountAggregate createAccount(String aggregateId, String name, String accountType, String currency) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Account name must not be blank");
        }
        if (accountType == null || !isValidAccountType(accountType)) {
            throw new IllegalArgumentException("Invalid account type: " + accountType
                    + ". Must be one of: " + ACCOUNT_TYPE_CASH + ", " + ACCOUNT_TYPE_BANK + ", " + ACCOUNT_TYPE_CREDIT);
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency must not be blank");
        }

        AccountAggregate aggregate = new AccountAggregate();
        aggregate.applyAndCollect(new AccountCreated(
                UUID.randomUUID(),
                aggregateId,
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                name,
                accountType,
                currency,
                null
        ));
        return aggregate;
    }

    public void renameAccount(String newName) {
        assertNotArchived();
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("New account name must not be blank");
        }
        if (newName.equals(this.name)) {
            throw new IllegalArgumentException("New name is the same as the current name");
        }
        applyAndCollect(new AccountRenamed(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                newName,
                Instant.now(),
                null
        ));
    }

    public void archiveAccount() {
        if (this.archived) {
            throw new IllegalStateException("Account is already archived");
        }
        applyAndCollect(new AccountArchived(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                Instant.now(),
                null
        ));
    }

    public void recordIncome(String transactionId, BigDecimal amount, String description, String category, Instant occurredAt) {
        assertNotArchived();
        assertValidTransaction(transactionId, amount, description, category);
        assertTransactionIdUnique(transactionId);
        applyAndCollect(new IncomeRecorded(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                transactionId,
                amount,
                description,
                category,
                occurredAt,
                null
        ));
    }

    public void recordExpense(String transactionId, BigDecimal amount, String description, String category, Instant occurredAt) {
        assertNotArchived();
        assertValidTransaction(transactionId, amount, description, category);
        assertTransactionIdUnique(transactionId);
        if (!ACCOUNT_TYPE_CREDIT.equals(accountType) && balance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient balance: " + balance
                    + " for expense of " + amount);
        }
        applyAndCollect(new ExpenseRecorded(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                transactionId,
                amount,
                description,
                category,
                occurredAt,
                null
        ));
    }

    public void recordTransfer(String transactionId, String toAccountId, BigDecimal amount, String description, Instant occurredAt) {
        assertNotArchived();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description must not be blank");
        }
        assertTransactionIdUnique(transactionId);
        if (accountId.value().equals(toAccountId)) {
            throw new IllegalArgumentException("Cannot transfer to the same account");
        }
        if (!ACCOUNT_TYPE_CREDIT.equals(accountType) && balance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient balance: " + balance
                    + " for transfer of " + amount);
        }
        applyAndCollect(new TransferRecorded(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                transactionId,
                accountId.value(),
                toAccountId,
                amount,
                description,
                occurredAt,
                null
        ));
    }

    public void categorizeTransaction(String transactionId, String category) {
        assertNotArchived();
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Category must not be blank");
        }
        TransactionId txId = new TransactionId(transactionId);
        TransactionRecord existing = transactions.get(txId);
        if (existing == null) {
            throw new IllegalArgumentException("Transaction not found: " + transactionId);
        }
        if (existing.category() != null && existing.category().value().equals(category)) {
            throw new IllegalArgumentException("Transaction is already in category: " + category);
        }
        applyAndCollect(new TransactionCategorized(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                transactionId,
                category,
                Instant.now(),
                null
        ));
    }

    public void correctTransaction(String originalTransactionId, String correctionTransactionId, String correctedFields) {
        assertNotArchived();
        TransactionId originalTxId = new TransactionId(originalTransactionId);
        TransactionRecord existing = transactions.get(originalTxId);
        if (existing == null) {
            throw new IllegalArgumentException("Original transaction not found: " + originalTransactionId);
        }
        if ("CORRECTED".equals(existing.status())) {
            throw new IllegalStateException("Transaction is already corrected: " + originalTransactionId);
        }
        assertTransactionIdUnique(correctionTransactionId);
        applyAndCollect(new TransactionCorrected(
                UUID.randomUUID(),
                accountId.value(),
                AGGREGATE_TYPE,
                null,
                Instant.now(),
                originalTransactionId,
                correctionTransactionId,
                correctedFields,
                Instant.now(),
                null
        ));
    }

    // ─── event handlers ───────────────────────────────────────────────

    @Override
    protected void registerHandlers(EventHandlerRegistry registry) {
        registry.register(AccountCreated.class, this::onAccountCreated);
        registry.register(AccountArchived.class, this::onAccountArchived);
        registry.register(AccountRenamed.class, this::onAccountRenamed);
        registry.register(ExpenseRecorded.class, this::onExpenseRecorded);
        registry.register(IncomeRecorded.class, this::onIncomeRecorded);
        registry.register(TransactionCategorized.class, this::onTransactionCategorized);
        registry.register(TransactionCorrected.class, this::onTransactionCorrected);
        registry.register(TransferRecorded.class, this::onTransferRecorded);
    }

    private void onAccountCreated(AccountCreated event) {
        if (accountId != null) {
            throw new IllegalStateException("Account " + accountId.value() + " is already created");
        }
        this.accountId = new AccountId(event.aggregateId());
        this.name = event.name();
        this.accountType = event.accountType();
        this.currency = event.currency();
        this.archived = false;
        this.balance = BigDecimal.ZERO;
        this.transactions = new LinkedHashMap<>();
    }

    private void onAccountRenamed(AccountRenamed event) {
        this.name = event.newName();
    }

    private void onAccountArchived(AccountArchived event) {
        this.archived = true;
    }

    private void onExpenseRecorded(ExpenseRecorded event) {
        this.balance = this.balance.subtract(event.amount());
        this.transactions.put(
                new TransactionId(event.transactionId()),
                new TransactionRecord(
                        new TransactionId(event.transactionId()),
                        "EXPENSE",
                        event.amount(),
                        event.description(),
                        event.category() != null ? new Category(event.category()) : null,
                        event.transactionOccurredAt(),
                        "ACTIVE",
                        null
                )
        );
    }

    private void onIncomeRecorded(IncomeRecorded event) {
        this.balance = this.balance.add(event.amount());
        this.transactions.put(
                new TransactionId(event.transactionId()),
                new TransactionRecord(
                        new TransactionId(event.transactionId()),
                        "INCOME",
                        event.amount(),
                        event.description(),
                        event.category() != null ? new Category(event.category()) : null,
                        event.transactionOccurredAt(),
                        "ACTIVE",
                        null
                )
        );
    }

    private void onTransactionCategorized(TransactionCategorized event) {
        TransactionId txId = new TransactionId(event.transactionId());
        TransactionRecord existing = this.transactions.get(txId);
        if (existing == null) {
            throw new IllegalStateException("Transaction not found during rehydration: " + event.transactionId());
        }
        this.transactions.put(txId, new TransactionRecord(
                existing.transactionId(),
                existing.type(),
                existing.amount(),
                existing.description(),
                new Category(event.category()),
                existing.occurredAt(),
                existing.status(),
                existing.correctionOf()
        ));
    }

    private void onTransactionCorrected(TransactionCorrected event) {
        TransactionId originalTxId = new TransactionId(event.originalTransactionId());
        TransactionRecord existing = this.transactions.get(originalTxId);
        if (existing == null) {
            throw new IllegalStateException("Original transaction not found during rehydration: " + event.originalTransactionId());
        }
        this.transactions.put(originalTxId, new TransactionRecord(
                existing.transactionId(),
                existing.type(),
                existing.amount(),
                existing.description(),
                existing.category(),
                existing.occurredAt(),
                "CORRECTED",
                existing.correctionOf()
        ));

        TransactionId correctionTxId = new TransactionId(event.correctionTransactionId());
        this.transactions.put(correctionTxId, new TransactionRecord(
                correctionTxId,
                "CORRECTION",
                BigDecimal.ZERO,
                event.correctedFields(),
                existing.category(),
                Instant.now(),
                "CORRECTION",
                originalTxId
        ));
    }

    private void onTransferRecorded(TransferRecorded event) {
        String ownId = this.accountId.value();
        boolean isSource = ownId.equals(event.fromAccountId());
        boolean isDest = ownId.equals(event.toAccountId());

        if (isSource && isDest) {
            throw new IllegalStateException("Transfer from and to the same account: " + ownId);
        }

        TransactionId txId = new TransactionId(event.transactionId());

        if (isSource) {
            this.balance = this.balance.subtract(event.amount());
            this.transactions.put(txId, new TransactionRecord(
                    txId, "TRANSFER_OUT", event.amount(), event.description(),
                    null, event.transactionOccurredAt(), "ACTIVE", null
            ));
        } else if (isDest) {
            this.balance = this.balance.add(event.amount());
            this.transactions.put(txId, new TransactionRecord(
                    txId, "TRANSFER_IN", event.amount(), event.description(),
                    null, event.transactionOccurredAt(), "ACTIVE", null
            ));
        } else {
            throw new IllegalStateException("Transfer event does not involve account " + ownId);
        }
    }

    // ─── guards ───────────────────────────────────────────────────────

    private void assertNotArchived() {
        if (archived) {
            throw new IllegalStateException("Account " + accountId.value() + " is archived");
        }
    }

    private void assertValidTransaction(String transactionId, BigDecimal amount, String description, String category) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be positive");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description must not be blank");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Category must not be blank");
        }
    }

    private void assertTransactionIdUnique(String transactionId) {
        if (transactions.containsKey(new TransactionId(transactionId))) {
            throw new IllegalArgumentException("Duplicate transaction ID: " + transactionId);
        }
    }

    private static boolean isValidAccountType(String type) {
        return ACCOUNT_TYPE_CASH.equals(type) || ACCOUNT_TYPE_BANK.equals(type) || ACCOUNT_TYPE_CREDIT.equals(type);
    }

    public LinkedHashMap<TransactionId, TransactionRecord> getTransactions() {
        return new LinkedHashMap<>(transactions);
    }
}

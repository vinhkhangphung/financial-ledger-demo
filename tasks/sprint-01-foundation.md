# Sprint 1 — Foundation & Core Domain

**Goal:** Working app that can create accounts, record income and expenses, and display account balances derived from event replay. End-to-end event sourcing loop is functional.

**Estimate:** 8 tickets, ~ 20 story points

---

## T2 — Domain value objects and event types

**Estimate:** 2 SP  
**Depends on:** T1  
**Labels:** `domain`, `modelling`

### Description

Create all immutable value objects and event records in the domain layer. Use Java records (preferred for Java 21) or Lombok `@Value` classes. All events implement a common `Event` interface.

**Steps:**

1. In `domain/valueobject/`, create the following records:

   - **`Money`** — `BigDecimal amount`, `String currency`. Factory `static Money of(BigDecimal amount)`. Validate: amount must be non-null, currency must be non-blank. Add `equals`/`hashCode`.
   - **`AccountId`** — wraps a `String` (UUID string). Factory `static AccountId generate()` returns `new AccountId(UUID.randomUUID().toString())`. Accept constructor from String for loading.
   - **`TransactionId`** — same pattern as `AccountId`.
   - **`Category`** — wraps a `String`. Provide static constants: `FOOD`, `RENT`, `TRANSPORT`, `UTILITIES`, `SALARY`, `OTHER`. Validate not blank.
   - **`Description`** — wraps a `String`. Validate non-null, max 500 characters.
   - **`YearMonth`** — `int year`, `int month`. Factory `static YearMonth from(LocalDate date)`. Include `static YearMonth from(int year, int month)`.

2. In `domain/event/`, create the `Event` interface:

   ```java
   public interface Event {
       UUID getEventId();
       String getAggregateId();
       String getAggregateType();
       Long getAggregateVersion();
       String getEventType();
       Instant getOccurredAt();
   }
   ```

3. Create these event records (all implementing `Event`):

   | Event | Specific payload fields beyond `Event` interface |
   |---|---|
   | `AccountCreated` | `String name`, `String accountType` (CASH/BANK/CREDIT), `String currency` |
   | `AccountRenamed` | `String newName`, `Instant changedAt` |
   | `AccountArchived` | `Instant archivedAt` |
   | `IncomeRecorded` | `String transactionId`, `BigDecimal amount`, `String description`, `String category`, `Instant transactionOccurredAt` |
   | `ExpenseRecorded` | same fields as `IncomeRecorded` |
   | `TransferRecorded` | `String transactionId`, `String fromAccountId`, `String toAccountId`, `BigDecimal amount`, `String description`, `Instant transactionOccurredAt` |
   | `TransactionCategorized` | `String transactionId`, `String category`, `Instant changedAt` |
   | `TransactionCorrected` | `String originalTransactionId`, `String correctionTransactionId`, `String correctedFields` (JSON string), `Instant correctedAt` |

   Each event record is immutable. Use a Java record. The `Event` interface methods map to fields that **every** event has: `UUID eventId`, `String aggregateId`, `String aggregateType` (always `"ACCOUNT"`), `Long aggregateVersion`, `String eventType` (the class simple name or a string constant), `Instant occurredAt`. Each event record includes these common fields plus the type-specific ones above.

4. Add a simple `EventTypeResolver` helper (in `domain/event/`) that maps event type strings to classes, for deserialization later. A basic `Map<String, Class<? extends Event>>` is sufficient for now.

### Acceptance criteria

1. All value objects compile, are immutable (records/final fields), and validate in constructor
2. All event records compile and implement `Event`
3. `Money.of(BigDecimal.valueOf(-1))` throws or returns a validated result (decide whether negative amounts are allowed per the spec — they should be positive in commands, but the value object itself can be agnostic)
4. `Category` has the six named constants
5. `EventTypeResolver` can resolve `"IncomeRecorded"` → `IncomeRecorded.class`

---

## T3 — AccountAggregate: rehydration and command handling

**Estimate:** 4 SP  
**Depends on:** T2  
**Labels:** `domain`, `core` (most critical ticket)

### Description

Build the `AccountAggregate` class — the central domain object that enforces business rules and emits events. The aggregate reconstructs its in-memory state from historical events and generates new events in response to commands. It never stores state directly; state exists only after rehydration.

### Architecture

The aggregate extends `BaseAggregate`, which provides:
- **Rehydration** — `rehydrate(List<Event>)` replays events in order through registered handlers, setting the aggregate version from stored event versions.
- **Command handling** — `applyAndCollect(Event)` dispatches events to handlers, increments the internal version, and collects uncommitted events. Callers retrieve uncommitted events via `getUncommittedEvents()` and clear them with `markEventsCommitted()`.
- **Event dispatch** — uses `EventHandlerRegistry` with typed handler registration. Each aggregate subclass implements `registerHandlers(Registry)` to wire event types to handler methods.

`AccountAggregate` is `final class` extending `BaseAggregate`. It registers handlers for all 8 event types.

### Rehydration mechanics

`BaseAggregate.mutate(Event)` dispatches to the registered handler and sets `this.version = event.version()`. The aggregate version tracks the highest stored event version. During rehydration:
- `AccountCreated` → sets `accountId` (from `event.aggregateId()` — **never regenerated**), `name`, `accountType`, `currency`, initializes `balance = 0`, `archived = false`, `transactions = new LinkedHashMap<>()`
- `AccountRenamed` → updates `name`
- `AccountArchived` → sets `archived = true`
- `IncomeRecorded` → `balance += amount`, adds `INCOME` `TransactionRecord`
- `ExpenseRecorded` → `balance -= amount`, adds `EXPENSE` `TransactionRecord`
- `TransferRecorded` → if source: `balance -= amount` + `TRANSFER_OUT` record; if destination: `balance += amount` + `TRANSFER_IN` record
- `TransactionCategorized` → updates `Category` on existing `TransactionRecord`
- `TransactionCorrected` → marks original as `CORRECTED`, adds `CORRECTION` record with `correctionOf` link

### Command handling

Commands are methods on `AccountAggregate` returning `void`. Events are collected in `uncommittedEvents`. The factory method creates a fresh aggregate; subsequent commands operate on an existing (rehydrated) aggregate.

| Command | Event produced | Key validations |
|---|---|---|
| `createAccount(id, name, type, currency)` | `AccountCreated` | name not blank, type ∈ {CASH, BANK, CREDIT}, currency not blank |
| `renameAccount(newName)` | `AccountRenamed` | not archived, name not blank, different from current |
| `archiveAccount()` | `AccountArchived` | not already archived |
| `recordIncome(txId, amount, desc, cat, at)` | `IncomeRecorded` | not archived, amount > 0, desc/cat not blank, txId unique |
| `recordExpense(txId, amount, desc, cat, at)` | `ExpenseRecorded` | same + balance ≥ amount (except CREDIT accounts) |
| `recordTransfer(txId, toAccount, amount, desc, at)` | `TransferRecorded` | not archived, amount > 0, desc not blank, txId unique, source ≠ dest, balance ≥ amount (non-credit) |
| `categorizeTransaction(txId, category)` | `TransactionCategorized` | not archived, tx exists, category differs from current |
| `correctTransaction(origTxId, corrTxId, fields)` | `TransactionCorrected` | not archived, original tx exists and not already corrected, correction txId unique |

### Account ID strategy

The account ID is **not generated by the aggregate**. It is provided externally (by `EventStore`) and passed to `createAccount`. During rehydration, the `AccountCreated` event's `aggregateId()` is used — this ensures the ID is preserved across rehydration cycles and never regenerated.

### Business invariants

1. An account cannot be created twice — `onAccountCreated` throws if `accountId` is already set
2. Archived accounts reject all mutating commands (rename, income, expense, transfer, categorize, correct)
3. Expense and transfer from non-credit accounts cannot exceed current balance
4. Credit accounts allow negative balance (overdraft)
5. Transaction IDs must be unique per account
6. Transfer source and destination must differ
7. A transaction can only be corrected once
8. Correction transaction IDs must not collide with existing transactions

### Acceptance criteria

1. No Spring dependency — the aggregate has zero Spring annotations ✓
2. Unit-testable in isolation: create an aggregate from events, verify balance and state ✓
3. Rehydration test: create 3 events (AccountCreated, IncomeRecorded, ExpenseRecorded), rehydrate, assert balance = income - expense ✓
4. Command validation: calling `recordExpense` on an archived account throws ✓
5. Transfer: `recordTransfer` on a non-archived account returns a `TransferRecorded` event with correct fields ✓
6. Account ID is preserved from event store — rehydrated aggregate has the same `accountId` as the `AccountCreated` event's `aggregateId` ✓
7. Version tracking: version starts at 1 after `createAccount` and increments with each command ✓

---

## T4 — Event store implementation (JDBC + JSON serialization)

**Estimate:** 2 SP  
**Depends on:** T1, T2  
**Labels:** `infrastructure`, `persistence`

### Description

Implement the `EventStore` interface against H2 using Spring `JdbcTemplate` (or `NamedParameterJdbcTemplate`). Also create a JSON serializer that can round-trip event objects to/from the `event_payload` column.

**Steps:**

1. In `infrastructure/eventstore/`, create the `EventStore` interface:
   ```java
   List<Event> loadStream(String aggregateId);
   List<Event> loadAll();
   void append(String aggregateId, Long expectedVersion, List<Event> events);
   Long getStreamVersion(String aggregateId);
   ```

2. Create `JdbcEventStore` implementing `EventStore`. Use constructor-injected `JdbcTemplate`.
   - `loadStream(aggregateId)` → `SELECT * FROM event_store WHERE aggregate_id = ? ORDER BY aggregate_version ASC`
   - `loadAll()` → `SELECT * FROM event_store ORDER BY occurred_at ASC, aggregate_version ASC`
   - `append(aggregateId, expectedVersion, events)` → in a `@Transactional` method:
       1. Read current max `aggregate_version` for this `aggregateId` (use `SELECT COALESCE(MAX(aggregate_version), 0)`)
       2. If `expectedVersion != null` and `currentVersion != expectedVersion`, throw `OptimisticConcurrencyException`
       3. For each event, assign incremented version (`currentVersion + i`) and store `stored_at = Instant.now()`
       4. Batch insert all events
   - `getStreamVersion(aggregateId)` → return max version or 0

3. In `infrastructure/eventstore/`, create `JsonEventSerializer`:
   - Uses Jackson `ObjectMapper`
   - `String serialize(Event event)` → JSON string
   - `Event deserialize(String eventType, String json)` → use `EventTypeResolver` to find the class, then deserialize
   - Store/read both `eventType` and `event_payload` columns; `metadata_payload` can be a JSON of `{eventId, aggregateId, aggregateType, eventType, aggregateVersion, occurredAt}` for readability

4. Create a custom `OptimisticConcurrencyException` (extends `RuntimeException`) in the infrastructure layer.

### Acceptance criteria

1. Integration test: write 3 events to the event store, load them back, verify they match
2. `loadAll()` returns events across all streams sorted by occurrence time
3. `append` with wrong `expectedVersion` throws `OptimisticConcurrencyException`
4. `append` with null `expectedVersion` works (no version check)
5. Serialized JSON can be deserialized back to the same event type with correct field values

---

## T5 — Command gateway and application service layer

**Estimate:** 2 SP  
**Depends on:** T3, T4  
**Labels:** `application`, `orchestration`

### Description

Wire up the application service layer that receives commands from controllers, loads aggregates, calls command handlers, persists events, and updates projections. This is the "glue" between the web layer and the domain.

**Steps:**

1. In `infrastructure/projection/`, create the `ProjectionUpdater` interface:
   ```java
   void onEvent(Event event);
   void rebuildFrom(List<Event> allEvents);
   ```
   (Implementation comes later in T8; for now, a no-op or logging implementation is fine.)

2. In `application/service/`, create `AccountService`:
   - Constructor injects: `EventStore`, `ProjectionUpdater`
   - Methods:
     - `AccountAggregate getAccount(String accountId)` → loads stream, calls `AccountAggregate.rehydrate(events)`
     - `void handle(CreateAccount command)` → creates a fresh aggregate (no stream to load), calls `aggregate.handle(command)`, appends events to store (null expected version since it's a new stream), passes each event to `ProjectionUpdater.onEvent()`
     - `void handle(RecordIncome command)` → loads aggregate, calls `aggregate.handle(command)`, appends with expected version = aggregate.version, updates projection
     - `void handle(RecordExpense command)` → same pattern
     - `List<AccountAggregate> getAllAccounts()` → load all aggregates (hint: get distinct `aggregate_id`s from event store, rehydrate each)

3. Create the command records used by the service in `application/command/`:
   - `CreateAccount(String name, String type, String currency)`
   - `RecordIncome(String accountId, BigDecimal amount, String description, String category, Instant occurredAt)`
   - `RecordExpense(String accountId, BigDecimal amount, String description, String category, Instant occurredAt)`
   - (Transfer, Correct, Categorize, Rename, Archive commands can be added later)

4. In `application/dto/`, create response DTOs:
   - `AccountSummary(String id, String name, String type, String currency, BigDecimal balance, int transactionCount, String lastActivityAt, boolean archived)`
   - `TransactionItem(String id, String type, BigDecimal amount, String description, String category, Instant occurredAt, String status)`

### Acceptance criteria

1. `AccountService.handle(CreateAccount)` creates an event stream in the DB
2. `AccountService.handle(RecordExpense)` loads an existing aggregate, emits an event, and updates the store with the correct version
3. Calling two writes to the same aggregate concurrently triggers `OptimisticConcurrencyException` if expected version mismatches
4. `AccountService.getAllAccounts()` returns all rehydrated aggregates

---

## T6 — Web controllers: account CRUD pages

**Estimate:** 2 SP  
**Depends on:** T5  
**Labels:** `web`, `ui`

### Description

Create Spring MVC controllers and Thymeleaf templates for account management. This gives a visual way to create, list, view, and archive accounts. Uses the application service from T5 — no domain logic in controllers.

**Steps:**

1. In `src/main/resources/templates/`, create a base layout template:
   - `fragments/layout.html` — includes `<html>`, `<head>`, navigation bar (links to Dashboard, Accounts, Transactions, Reports, Admin), and a `<div th:fragment="content">` placeholder
   - Use minimal CSS (inline `<style>` or a simple stylesheet in `static/css/style.css`)

2. Create `web/controller/AccountController`:
   - `GET /accounts` → list all accounts. Call `accountService.getAllAccounts()`, pass to template
   - `GET /accounts/new` → show "create account" form
   - `POST /accounts` → bind `CreateAccount` command from form, call `accountService.handle(command)`, redirect to `/accounts`
   - `GET /accounts/{id}` → show account detail: name, type, current balance, transaction history
   - `POST /accounts/{id}/archive` → archive the account, redirect to `/accounts/{id}`
   - `POST /accounts/{id}/rename` → rename the account, redirect to `/accounts/{id}`

3. Create Thymeleaf templates under `templates/accounts/`:
   - `list.html` — table of accounts with columns: Name, Type, Balance, Status (Active/Archived), Actions column with "View" and "Archive" links
   - `new.html` — form with fields: Name (text), Type (dropdown: Cash/Bank/Credit), Currency (text, default "VND")
   - `detail.html` — header showing account name + type + balance, section with transaction history (simple table: Date, Type, Amount, Description, Category)

4. Use `@Valid` and `BindingResult` for form validation. Show validation errors inline next to form fields.

5. Add a `HomeController` or redirect from `GET /` → `/accounts`.

### Acceptance criteria

1. Navigating to `/accounts` shows an empty list (no accounts created yet)
2. Clicking "Create Account" → filling in form → submitting creates an account and shows it in the list
3. Account detail page shows balance = 0 for a new account
4. Archiving an account sets the archived flag and shows "Archived" badge on the detail page
5. No `NullPointerException` or raw stack traces in the browser — errors show friendly messages

---

## T7 — Web controllers: transaction recording (income & expense)

**Estimate:** 2 SP  
**Depends on:** T6  
**Labels:** `web`, `ui`

### Description

Add transaction recording to the web UI. Users can add income and expense transactions from either the account detail page or dedicated transaction pages. Every transaction is recorded as an event and reflected in the account's balance immediately via rehydration.

**Steps:**

1. Create `web/controller/TransactionController`:
   - `GET /transactions` → show recent transactions across all accounts (for now, just redirect to dashboard or list the last N events)
   - `GET /transactions/new-income` → show income form
   - `GET /transactions/new-expense` → show expense form
   - `POST /transactions/income` → bind `RecordIncome` command from form, call `accountService.handle(command)`, redirect to `/accounts/{id}` (the account the user chose)
   - `POST /transactions/expense` → bind `RecordExpense` command from form, same pattern

2. Create Thymeleaf templates under `templates/transactions/`:
   - `income-form.html` — fields: Account (dropdown of active accounts), Amount (positive number), Description (text), Category (dropdown), Date (defaults to today)
   - `expense-form.html` — same form layout

3. On the Account detail page (`accounts/detail.html`), add "Record Income" and "Record Expense" buttons that link to `/transactions/new-income?accountId=XXX` and `/transactions/new-expense?accountId=XXX` to pre-select the account.

4. After recording a transaction, the account detail page should show the updated balance and the new transaction in the history table.

5. Add validation:
   - Amount must be > 0
   - Account must be selected
   - Description must not be blank
   - Category must be selected

### Acceptance criteria

1. Recording an income of 100,000 to a Checking account updates its balance to 100,000
2. Recording an expense of 30,000 reduces balance to 70,000
3. Transaction history on the account detail page shows both transactions with correct amounts and types
4. Submitting an empty form shows validation errors next to each field
5. Cannot record income/expense on an archived account (shows error message)

---

## T8 — Projection infrastructure + Account Summary read model

**Estimate:** 3 SP  
**Depends on:** T4, T5  
**Labels:** `projection`, `read-model`

### Description

Build the first read model: `projection_account_summary`. Instead of loading and replaying every account aggregate on every page load, the app maintains a lightweight projection table that is updated incrementally as events arrive and can be rebuilt from scratch.

**Steps:**

1. Create Flyway migration `V2__create_projections.sql`:

   ```sql
   CREATE TABLE projection_account_summary (
       account_id          VARCHAR(36) NOT NULL PRIMARY KEY,
       name               VARCHAR(255) NOT NULL,
       account_type       VARCHAR(50) NOT NULL,
       currency           VARCHAR(10) NOT NULL,
       current_balance    DECIMAL(19,2) NOT NULL DEFAULT 0,
       transaction_count  INT NOT NULL DEFAULT 0,
       last_activity_at   TIMESTAMP,
       archived           BOOLEAN NOT NULL DEFAULT FALSE
   );
   ```

2. In `infrastructure/projection/`, create `AccountSummaryRepository`:
   - `void upsert(AccountSummary projection)` → `INSERT ... ON DUPLICATE KEY UPDATE` (or `MERGE` for H2)
   - `List<AccountSummary> findAll()`
   - `Optional<AccountSummary> findById(String accountId)`
   - `void deleteAll()`

3. Create `AccountSummary` DTO in `application/dto/`:
   ```java
   record AccountSummary(String accountId, String name, String accountType, String currency,
                         BigDecimal currentBalance, int transactionCount,
                         LocalDateTime lastActivityAt, boolean archived) {}
   ```

4. Create `AccountSummaryProjection` implementing `ProjectionUpdater`:
   - `onEvent(Event event)` → switch on event type:
     - `AccountCreated` → insert a row with balance 0
     - `AccountRenamed` → update name
     - `AccountArchived` → set archived = true
     - `IncomeRecorded` → add amount to balance, increment transaction count, update last activity
     - `ExpenseRecorded` → subtract amount from balance, same update
     - `TransferRecorded` → find both accounts (from and to), subtract from source, add to destination
   - `rebuildFrom(List<Event> allEvents)` → delete all rows, then replay all events through `onEvent()`

5. Register the real `AccountSummaryProjection` as the `ProjectionUpdater` bean (Spring `@Component`). This replaces the no-op version from T5.

6. Update `AccountService.getAllAccounts()` to read from the projection table instead of rehydrating aggregates. Rehydration is still used for single-account command handling.

### Acceptance criteria

1. After creating an account (via command handler → event append → projection update), the account appears in `projection_account_summary` table
2. After recording income, the projection row has updated balance and transaction count
3. `rebuildFrom(allEvents)` correctly reconstructs all projection rows from the raw event store
4. The `/accounts` page reads from projection and shows the same data as aggregate rehydration would

---

## Dependency graph

```
T1 (H2 + schema)
 ├── T2 (value objects + events)
 │    ├── T3 (AccountAggregate)
 │    └── T4 (EventStore + serialization)
 │         ├── T5 (Application service)
 │         │    ├── T6 (Account pages)
 │         │    │    └── T7 (Transaction pages)
 │         │    └── T8 (Projections + Account Summary)
 │         └── (T8 also depends on T4 directly)
 └── (T8 needs T1 for migration)
```

---

## Summary

| Ticket | Name | SP | Depends On |
|---|---|---|---|
| T1 | H2 + event_store schema | 1 | — |
| T2 | Value objects + event types | 2 | T1 |
| T3 | AccountAggregate rehydration + commands | 4 | T2 |
| T4 | JDBC EventStore + JSON serialization | 2 | T1, T2 |
| T5 | Command gateway + application services | 2 | T3, T4 |
| T6 | Account CRUD web pages | 2 | T5 |
| T7 | Transaction recording pages | 2 | T6 |
| T8 | Projection infrastructure + Account Summary | 3 | T4, T5 |

**Total: 18 SP**

After Sprint 1 is done, the app can: create accounts, record income/expense, show balances (from projections and from rehydration), and list transaction history per account. The event sourcing loop is end-to-end valid.

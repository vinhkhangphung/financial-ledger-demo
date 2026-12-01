# Sprint 1 — Foundation & Core Domain

**Status:** In progress, reviewed 2026-12-02. The backend event-sourcing loop, account pages, and income/expense forms work; the original end-to-end goal is not yet met because a real read-model projection is missing.

**Goal:** Create accounts, record income and expenses through the web UI, and display balances and transaction history derived from persisted events.

The original estimate was 8 tickets and 18 story points. Implementation choices have changed since that estimate; this page records the current state and the remaining acceptance work.

## Current implementation

- Java 21 and Spring Boot 4 use PostgreSQL, Docker Compose, and Flyway migrations V1–V4. H2 is no longer the project database.
- The eight immutable account event records implement `Event`. `EventTypeResolver` discovers implementations; the event type defaults to the class name and can be overridden by an implementation.
- `AccountAggregate` applies events through methods marked `@EventSourcingHandler`. `BaseAggregate.rehydrate(List<RecordedEvent>)` requires a complete, ordered stream and takes the aggregate version from each stored `stream_version`. Event payloads do not carry stream versions.
- Commands mutate the in-memory aggregate and return one event. `AccountServiceImpl` captures the persisted version before the command, appends the event with optimistic concurrency, then invokes `ProjectionUpdater`. The service does not wrap both calls in one transaction, and `apply()` advances the aggregate's in-memory version before append succeeds. There is no uncommitted-event collection or `markEventsCommitted()` API.
- Account create, list, detail, rename, and archive routes and templates exist. Income and expense forms can be opened from an account or the navigation menu; submissions use `RecordBalanceChangeCommand` and redirect to the updated account detail page. `/` redirects to `/accounts`, and navigation only links to implemented pages. `GlobalControllerAdvice` provides error pages and a concurrency retry message.
- `Money` and `Description` enforce non-null/non-blank construction rules directly, including when AspectJ validation is unavailable.
- `ProjectionUpdaterImpl` only logs warnings. There are no projection tables. `loadAll()` sorts by event occurrence time, which is not a durable cross-account append order; account replay itself uses each stream's stored version.
- The full Gradle suite passed 103 tests against the local PostgreSQL database at the 2026-12-02 review. The suite includes value-object validation, aggregate replay, handler discovery, serialization, event-store integration, and transaction-page tests.

## Ticket status

| Ticket | Current status | Evidence or remaining work |
|---|---|---|
| T1 — database and schema | Implemented with PostgreSQL | Flyway creates the event store and migrates it through V4; the original H2 choice is obsolete. |
| T2 — value objects and event types | Implemented for current scope | `Money` rejects null/non-positive amounts and blank currency; `Description` rejects blank or overlong text. Focused constructor tests cover the rules. |
| T3 — aggregate and replay | Implemented for current design; version follow-up needed | All eight event handlers and command methods exist; replay validates stream order and identity. Commands return events directly, but `apply()` increments the in-memory version before persistence succeeds. |
| T4 — JDBC event store and JSON | Implemented | Append, load, serialization, stored stream versions, and optimistic concurrency have PostgreSQL integration coverage. |
| T5 — application service | Backend implemented; transaction follow-up needed | Create, balance change, rename, and archive are wired. Append and projection callback are separate calls without an enclosing service transaction; the callback currently has no effect. |
| T6 — account pages | Implemented for current scope | Account routes and forms exist. `/` redirects to `/accounts`; the menu links to Accounts and the working transaction-entry page. |
| T7 — income and expense pages | Implemented for current scope | Both forms use the existing balance-change command, preselect active accounts from account detail, validate inputs, and return to updated event-derived balance/history. Controller and PostgreSQL-backed page tests cover successful and invalid submissions. |
| T8 — account summary projection | Not implemented | No projection migration, repository, real updater, rebuild path, or projection-backed account list exists. Delivery and rebuild ordering must be addressed with the projection. |

## Remaining Sprint 1 acceptance work

1. **Keep aggregate version tied to committed events (T3/T5).** `apply()` should change in-memory state without claiming a new persisted version; retain the loaded version as the command's expected version. The current service can discard the aggregate after append, so it need not advance that instance's committed version. If aggregate reuse is introduced, update its committed version only after the transaction commits and track pending events separately. Test the version seen after command application and after a failed append.
2. **Build the first real projection with atomic delivery (T8).** Add a PostgreSQL migration for account summary rows, implement incremental updates and rebuild from persisted events, replace the logging updater, and switch account listing to the read model. Have append return stored event positions for projection processing. Keep append and projection update in one service-level database transaction so either both commit or both roll back. Rebuild each account from its `stream_version`-ordered stream; do not use `loadAll()` timestamp order as a global cursor. Verify projection state against aggregate replay, and test rollback when a projection write fails.
3. **Verify the complete user flow.** From the web UI, create an account, record income and expense, confirm balance/history, archive it, and confirm further writes are rejected.

## Event-sourcing conventions retained

- `events.stream_version` is the authoritative position within one aggregate stream. A new stream expects version `0`; appends assign positions starting at `1`. `events.event_version` is a separate payload-schema version and is currently always `1`.
- Rehydration applies persisted events without regenerating event IDs or timestamps. `TransactionCorrected` replay uses the timestamp in the event.
- A per-stream version does not order events across accounts. The current `loadAll()` timestamp order only affects account-list ordering; it is not a replay or checkpoint guarantee. Sprint 1 account-summary rebuilds must use per-account streams. A future incremental cross-account projection or checkpoint needs a durable global position and retry/idempotency design.

Later transfer, categorization, correction, reporting, and dashboard work is tracked in [the backlog](backlog.md).

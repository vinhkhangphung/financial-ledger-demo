# Sprint 1 — Foundation & Core Domain

**Status:** Complete for the agreed Sprint 1 scope, verified 2026-12-02. Account creation, income and expense entry, account lists, and event-derived detail are backed by PostgreSQL and covered by the full test suite.

**Goal:** Create accounts, record income and expenses through the web UI, and display balances and transaction history derived from persisted events.

The original estimate was 8 tickets and 18 story points. Implementation choices have changed since that estimate; this page records the delivered scope and later follow-ups.

## Current implementation

- Java 21 and Spring Boot 4 use PostgreSQL, Docker Compose, and Flyway migrations V1–V5. H2 is no longer the project database. V5 adds only the account-summary projection table. The development database was reset when V5 was simplified; historical data preservation is not required at this stage.
- The eight immutable account event records implement `Event`. `EventTypeResolver` discovers implementations; the event type defaults to the class name and can be overridden by an implementation.
- `AccountAggregate` applies events through methods marked `@EventSourcingHandler`. `BaseAggregate.rehydrate(List<RecordedEvent>)` requires a complete, ordered stream and sets `committedVersion` from each stored `stream_version`. Event payloads do not carry stream versions.
- Commands mutate the in-memory aggregate and return one event without advancing `committedVersion`. `AccountServiceImpl` uses the last replayed version for optimistic concurrency. Each command appends its event and applies the assigned `RecordedEvent` to the projection in one database transaction. There is no uncommitted-event collection or `markEventsCommitted()` API; aggregate instances are discarded after each command.
- Account create, list, detail, rename, and archive routes and templates exist. Income and expense forms can be opened from an account or the navigation menu; submissions use `RecordBalanceChangeCommand` and redirect to the updated account detail page. `/` redirects to `/accounts`, and navigation only links to implemented pages. `GlobalControllerAdvice` provides error pages and a concurrency retry message.
- `Money` and `Description` enforce non-null/non-blank construction rules directly, including when AspectJ validation is unavailable.
- `projection_account_summary` stores account identity, balance, transaction count, last activity, archive state, creation time, and the last applied stream version and event ID. Account lists and transaction account choices read it; account detail and command validation still replay one event stream. The updater handles all eight account event types and rejects missing positions, conflicting events, and unknown events.
- An explicit internal rebuild service can clear and replay each account stream in `stream_version` order within one transaction. It does not run at startup. PostgreSQL transaction-level advisory locks give appends a shared lock and rebuilds an exclusive lock. `loadAll()` occurrence-time order is not used for projection replay.
- The full Gradle suite passed 110 tests against the reset local PostgreSQL database on 2026-12-02. Coverage includes assigned append positions, all eight projection event types, duplicate/conflicting/gapped delivery, explicit rebuild parity with aggregate replay, rollback on projection failure, an append waiting for rebuild, and the rendered create–income–expense–archive flow.

## Ticket status

| Ticket | Current status | Evidence or remaining work |
|---|---|---|
| T1 — database and schema | Implemented with PostgreSQL | Flyway creates the event store and migrates it through V5; the original H2 choice is obsolete. |
| T2 — value objects and event types | Implemented for current scope | `Money` rejects null/non-positive amounts and blank currency; `Description` rejects blank or overlong text. Focused constructor tests cover the rules. |
| T3 — aggregate and replay | Implemented for current design | All eight event handlers and command methods exist; replay validates stream order and identity. `committedVersion` advances only from stored events during replay; command application leaves it unchanged. |
| T4 — JDBC event store and JSON | Implemented | Append, load, serialization, stored stream versions, and optimistic concurrency have PostgreSQL integration coverage. |
| T5 — application service | Implemented | Create, balance change, rename, and archive append and update the projection inside a service-level transaction. A projection failure rolls back the event append. |
| T6 — account pages | Implemented for current scope | Account routes and forms exist. `/` redirects to `/accounts`; the menu links to Accounts and the working transaction-entry page. |
| T7 — income and expense pages | Implemented for current scope | Both forms use the existing balance-change command, preselect active accounts from account detail, validate inputs, and return to updated event-derived balance/history. Controller and PostgreSQL-backed page tests cover successful and invalid submissions. |
| T8 — account summary projection | Implemented | V5 creates the read model; incremental updates, explicit online rebuild, and projection-backed account listing are verified against PostgreSQL. |

## Sprint 1 acceptance verification

The PostgreSQL integration suite checks that incremental and explicitly rebuilt account summaries match aggregate replay. The rendered web-flow test creates an account, records income and expense, checks the list and detail balance, archives the account, and rejects another transaction. The development PostgreSQL volume was reset, then Flyway applied the simplified V5 migration. No automatic backfill or initialization marker remains; a future production rollout will need a separate data migration plan.

## Event-sourcing conventions retained

- `events.stream_version` is the authoritative position within one aggregate stream. A new stream expects version `0`; appends assign positions starting at `1`. `events.event_version` is a separate payload-schema version and is currently always `1`.
- `BaseAggregate.getCommittedVersion()` reports the last stream position loaded during replay. Applying a new command event changes working state but leaves this value unchanged; a failed append requires a fresh aggregate loaded from the store.
- Rehydration applies persisted events without regenerating event IDs or timestamps. `TransactionCorrected` replay uses the timestamp in the event.
- A per-stream version does not order events across accounts. `loadAll()` still sorts by event occurrence time and is not a replay or checkpoint guarantee; the account-summary rebuild uses individual ordered streams. A future cross-account projection or checkpoint needs a durable global position and retry/idempotency design.

Later transfer, categorization, correction, reporting, and dashboard work is tracked in [the backlog](backlog.md).

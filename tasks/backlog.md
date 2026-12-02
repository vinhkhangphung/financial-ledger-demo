# Backlog

Future work, reviewed 2026-12-02 against the completed [Sprint 1 foundation](sprint-01-foundation.md). The account-summary projection and atomic command delivery are now implemented.

---

## Sprint 2 — Transfers, Corrections, and Dashboard

- **Transfer between accounts.** `TransferRecorded` and aggregate source/destination handlers already exist. Add an application command, service orchestration, and a form. Decide how both account streams are updated atomically, with expected-version checks for each stream; update both read models when the transfer succeeds.
- **Real transaction correction.** `TransactionCorrected` currently marks the original record as corrected and adds a zero-amount marker; it does not change the balance or replace the transaction's financial effect. Define reversal-and-replacement events and build the correction service and UI. Preserve an auditable link to the original transaction.
- **Categorization workflow.** `TransactionCategorized` and aggregate handling already exist. Add the service command, transaction-row action, and projection update; verify category changes survive replay.
- **Dashboard.** Build `/dashboard` with active-account totals, account cards, current-month income and expense, and recent transactions. Wire the existing navigation link once the route exists.
- **Additional read models.** After the Sprint 1 account summary projection, add PostgreSQL projections for monthly summary, category summary, and transaction timeline as needed by the dashboard and reports.

---

## Sprint 3 — Reports, Replay UI, and Polish

- **Monthly and category reports.** Add `/reports/monthly` and `/reports/categories` using projection-backed totals, including transfers and category changes.
- **Transaction timeline.** Add `/transactions` with date, account, and category filters plus stable pagination or sorting.
- **Replay/admin page.** Add projection counts, last rebuild time, reconciliation status, and a controlled rebuild action. Rebuild from persisted events without mutating the event store.
- **Cross-account replay cursor.** `loadAll()` currently sorts by event occurrence time, which is not append order. Add a durable global position and checkpoint strategy before using it for incremental cross-account projections or restartable rebuilds.
- **Consistency check.** Compare balances rebuilt from each account's event stream with the account summary projection and report mismatches.
- **Validation and UI polish.** Extend the existing `GlobalControllerAdvice` and concurrency message with inline errors for new forms. Improve responsive layout, currency formatting, and confirmations for archive or reversal actions.

---

## Sprint 4 — Testing and Hardening

- **Additional projection tests.** Extend the existing account-summary coverage when monthly, category, and timeline projections are added; include replay parity and duplicate delivery for each read model.
- **PostgreSQL persistence tests.** The current suite covers event round trips, outdated expected versions, and a stream-position collision. Add a real concurrent-writer test and a restart/reload persistence test; the old H2 crash test no longer matches the stack.
- **End-to-end browser tests.** Cover create account, income, expense, dashboard, projection rebuild, and consistency once those routes exist.
- **Event schema evolution.** The `event_version` column already exists but every write sets it to `1`. Define version-specific readers or upcasters and test historical payloads before changing event shapes. Do not add a second stream-version field to event payloads.
- **Delivery beyond the command transaction.** The account-summary projection now commits atomically with each command event. If future projections run asynchronously or in another service, add an outbox or durable global cursor, retry processing, and idempotent consumers.
- **Aggregate reuse and batched commands.** The current one-event service discards each aggregate, and `committedVersion` tracks only replayed events. If commands later emit batches or reuse aggregate instances, track pending events separately and acknowledge commitment only after the enclosing transaction succeeds.

Domain replay and command tests already exist; expand them for new behavior rather than repeating the current coverage.

---

## Icebox

- **Double-entry accounting.** Two-sided journal entries instead of single-account transactions.
- **Budget tracking.** Monthly budgets by category.
- **Recurring transactions.** Scheduled event creation for recurring entries.
- **Export to CSV.** Download event history or transactions.
- **Multiple currencies with exchange rates.** Define conversion and valuation rules.
- **Additional charts.** Balance-over-time and spending-category visualizations after the underlying projections exist.

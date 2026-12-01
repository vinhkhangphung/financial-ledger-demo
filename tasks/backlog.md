# Backlog

Future work, reviewed 2026-12-01 against the current implementation. Complete the [remaining Sprint 1 work](sprint-01-foundation.md#remaining-sprint-1-acceptance-work) before treating the later sprint themes as ready for delivery.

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
- **Validation and UI polish.** Extend the existing `GlobalControllerAdvice` and concurrency message with inline errors for new forms. Fix placeholder navigation, responsive layout, currency formatting, and confirmations for archive or reversal actions.

---

## Sprint 4 — Testing and Hardening

- **Projection tests.** Test incremental updates, replay rebuilds, duplicate delivery, and reconciliation against known event streams once projections exist.
- **PostgreSQL persistence tests.** The current suite covers event round trips, outdated expected versions, and a stream-position collision. Add a real concurrent-writer test and a restart/reload persistence test; the old H2 crash test no longer matches the stack.
- **End-to-end browser tests.** Cover create account, income, expense, dashboard, projection rebuild, and consistency once those routes exist.
- **Event schema evolution.** The `event_version` column already exists but every write sets it to `1`. Define version-specific readers or upcasters and test historical payloads before changing event shapes. Do not add a second stream-version field to event payloads.
- **Durable projection delivery.** The service calls the projection updater after event append; a failure can leave read models behind. Add retryable processing with a global checkpoint or an outbox, and make consumers idempotent.
- **Committed versus pending aggregate version.** `apply()` advances the in-memory version before append succeeds. Keep the expected persisted version separate if commands start producing batches or aggregates are reused after a failed append.

Domain replay and command tests already exist; expand them for new behavior rather than repeating the current coverage.

---

## Icebox

- **Double-entry accounting.** Two-sided journal entries instead of single-account transactions.
- **Budget tracking.** Monthly budgets by category.
- **Recurring transactions.** Scheduled event creation for recurring entries.
- **Export to CSV.** Download event history or transactions.
- **Multiple currencies with exchange rates.** Define conversion and valuation rules.
- **Additional charts.** Balance-over-time and spending-category visualizations after the underlying projections exist.

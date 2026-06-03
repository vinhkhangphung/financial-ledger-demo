# Backlog

These are feature ideas and general tasks for future sprints. Each will be broken down into detailed tickets when it's time to work on them.

---

## Sprint 2 — Transfers, Corrections, and Dashboard

- **Transfer between accounts.** Build the transfer form, wire up `TransferRecorded` event and aggregate handling for validations (source != dest, both must exist, amount > 0). Update projections so both source and destination account summaries reflect the transfer.

- **Transaction correction via reversal pattern.** Implement `TransactionReversed` event (mark original as REVERSED, optionally re-emit with corrected fields). Build the "correct this transaction" UI flow: user clicks a transaction, fills in corrected details, system appends reversal + replacement events.

- **Categorization of transactions.** Add a "Change Category" action on transaction rows. Wire `TransactionCategorized` event. Update the `TransactionRecord` status in the aggregate. Projection must reflect category changes.

- **Dashboard page.** Build `/dashboard` with: (a) total net worth across all active accounts, (b) account summary cards (name, balance, type), (c) income vs expense for current month, (d) recent 10 transactions.

- **Full projection tables.** Add Flyway migrations and projection updater logic for: `projection_monthly_summary`, `projection_category_summary`, `projection_transaction_timeline`. Each has its own Spring `@Component` projection class.

---

## Sprint 3 — Reports, Replay UI, and Polish

- **Monthly reports page.** `/reports/monthly` — table showing month-by-month income total, expense total, net total, transfer in/out.

- **Category breakdown page.** `/reports/categories` — table or simple bar chart showing spending by category per month. Could use a lightweight charting approach (CSS bars, or Chart.js CDN).

- **Transaction timeline page.** `/transactions` — searchable/sortable table of all transactions across all accounts with filters by date range, account, category.

- **Replay/admin page.** `/admin` — shows: total event count, total projection row counts, last rebuild timestamp, "Rebuild All Projections" button that calls `POST /admin/rebuild-projections`. Add a `ReplayService` that deletes all projection rows and replays the full event store.

- **Consistency check.** Add a reconciliation feature: compute balances from aggregate rehydration vs. projection table, report any mismatches on the admin page.

- **Validation polish.** Ensure every form has proper inline error messages. Add global `@ControllerAdvice` for clean error pages. Handle `OptimisticConcurrencyException` with a user-friendly retry prompt.

- **UI polish.** Consistent styling across all pages. Responsive navigation. Confirmation dialogs for destructive actions (archive, reversal). Formatting of currency amounts.

---

## Sprint 4 — Testing and Hardening

- **Domain unit tests.** Test `AccountAggregate.rehydrate()` with various event sequences. Test all handle() methods with valid and invalid inputs. Test balance computation correctness.

- **Projection tests.** For each projection, verify correct state after feeding a known sequence of events through `onEvent()` and `rebuildFrom()`.

- **Event store integration tests.** Test concurrent append with version conflicts. Test load after crash (data persisted in file-based H2).

- **End-to-end browser tests.** Use Selenium or Playwright to cover: create account → add income → add expense → verify dashboard → rebuild projections → verify consistency.

- **Event schema versioning.** Add an `event_schema_version` field and ensure the serializer tolerates unknown fields for forward compatibility.

---

## Icebox (nice-to-have, may never build)

- **Double-entry accounting.** Two-sided journal entries instead of single-account transactions.
- **Budget tracking.** Set monthly budgets per category and show progress bars.
- **Recurring transactions.** Scheduled auto-generated events (e.g., monthly rent).
- **Export to CSV.** Download the event log or transaction history as CSV.
- **Multiple currencies with exchange rates.**
- **Graphs and charts.** Replace Thymeleaf tables with a JS charting library for category spending pie charts and balance-over-time line charts.
- **Search and filtering.** Full-text search on descriptions, date range pickers, account/category filters.

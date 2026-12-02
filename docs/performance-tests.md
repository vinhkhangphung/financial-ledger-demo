# Containerized ledger integrity and performance tests

The normal `test` task and the dedicated `performanceTest` task use isolated PostgreSQL 17 Testcontainers. They never connect to or reset the development database. Both use Flyway V1–V5 from `database/sql`. Docker must be available.

Run locally:

```sh
./gradlew test performanceTest
```

The performance task writes `build/reports/performance/ledger.json` and prints phase durations and p95 values. It reports timings locally without applying the hardware-dependent limits. To enforce the same limits as CI, use `./gradlew performanceTest -PperfGate=true`. Add `-PperfJfr=true` to capture `build/reports/performance/ledger.jfr` for deeper profiling.

The generated workload has a fixed seed: 500 accounts with 50 events each, one account with 1,000 events, varied amounts and transaction dates, and archived and renamed accounts. Each run starts a fresh container. The report separates container startup, Flyway migration, application startup, seeding, warmup, incremental reconciliation, concurrent writes, explicit rebuild, and rebuild reconciliation. Setup and reconciliation timings are diagnostic and do not count against command latency limits.

CI runs on the public `ubuntu-24.04` GitHub Actions runner class. The enforced task requires at least four CPUs and 14 GiB visible memory. Three rounds measure 50 creates, 100 writes on distinct 50-event streams, 30 writes on the long stream, and 30 list reads per round. The gate uses the median round p95: create ≤150 ms, regular write ≤250 ms, long-stream write ≤750 ms, and list ≤250 ms. An explicit rebuild must finish within 60 seconds, and eight independent writers must commit at least 30 writes per second. Every metric reports p50, p95, p99, maximum, and throughput in JSON.

Integrity checks verify stored event counts and IDs, contiguous stream versions, projected last positions and event IDs, balances against independently tracked amounts and aggregate replay, rollback when projection writing fails, exactly one winner in a same-stream write race, all commits for independent writers, and unchanged results after explicit rebuild. A performance failure keeps its JSON and JUnit reports for diagnosis; the test does not relax limits or change production code automatically.

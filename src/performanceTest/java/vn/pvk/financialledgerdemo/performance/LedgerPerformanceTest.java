package vn.pvk.financialledgerdemo.performance;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.ObjectMapper;
import vn.pvk.financialledgerdemo.FinancialLedgerDemoApplication;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.application.command.RenameAccountCommand;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountId;
import vn.pvk.financialledgerdemo.domain.event.*;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.OptimisticConcurrencyException;
import vn.pvk.financialledgerdemo.infrastructure.projection.AccountSummaryRebuildService;
import vn.pvk.financialledgerdemo.infrastructure.projection.ProjectionUpdater;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import jdk.jfr.Recording;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LedgerPerformanceTest {
    private static final String IMAGE = "postgres:17@sha256:0027bef26712baaee437a4ea48fdf3d2d2e2bc5f0d81615374408ca320f3c7e3";
    private static final long SEED = 20261202L;
    private static final LocalDateTime BASE_TIME = LocalDateTime.of(2024, 1, 1, 0, 0);
    private final Map<String, Expected> expected = new LinkedHashMap<>();
    private final Map<String, Object> report = new LinkedHashMap<>();
    private final Map<String, Double> phases = new LinkedHashMap<>();
    private final Map<String, List<Map<String, Object>>> metrics = new LinkedHashMap<>();
    private AccountService service;
    private EventStore store;
    private ProjectionUpdater updater;
    private AccountSummaryRebuildService rebuild;
    private JdbcTemplate jdbc;
    private TransactionTemplate transaction;

    @Test
    void realisticLedgerIntegrityAndPerformance() throws Exception {
        boolean gate = Boolean.getBoolean("perf.gate");
        Path output = Path.of(System.getProperty("project.root", "."), "build/reports/performance");
        Files.createDirectories(output);
        long memoryBytes = physicalMemoryBytes();
        report.put("status", "started");
        report.put("seed", SEED);
        report.put("postgresImage", IMAGE);
        report.put("cpuCount", Runtime.getRuntime().availableProcessors());
        report.put("memoryBytes", memoryBytes);
        report.put("javaVersion", System.getProperty("java.version"));
        report.put("gateEnabled", gate);
        report.put("phasesMs", phases);
        report.put("metrics", metrics);
        report.put("limits", Map.of("createP95Ms", 150, "regularWriteP95Ms", 250,
                "hotWriteP95Ms", 750, "listP95Ms", 250, "rebuildMs", 60000,
                "concurrentWritesPerSecond", 30));

        PostgreSQLContainer postgres = new PostgreSQLContainer(
                DockerImageName.parse(IMAGE).asCompatibleSubstituteFor("postgres"));
        ConfigurableApplicationContext context = null;
        Recording recording = null;
        double rebuildMs = Double.NaN;
        double concurrentThroughput = Double.NaN;
        List<String> gateFailures = List.of();
        try {
            if (gate) {
                assertTrue(Runtime.getRuntime().availableProcessors() >= 4 && memoryBytes >= 14L * 1024 * 1024 * 1024,
                        "Enforced run requires at least 4 CPUs and 14 GiB RAM");
            }
            long start = System.nanoTime();
            postgres.start();
            phase("containerStart", start);

            start = System.nanoTime();
            Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .locations("filesystem:" + Path.of(System.getProperty("project.root", "."), "database/sql").toAbsolutePath())
                    .load().migrate();
            phase("flywayMigration", start);

            start = System.nanoTime();
            context = new SpringApplicationBuilder(FinancialLedgerDemoApplication.class)
                    .web(WebApplicationType.NONE)
                    .run("--spring.datasource.url=" + postgres.getJdbcUrl(),
                            "--spring.datasource.username=" + postgres.getUsername(),
                            "--spring.datasource.password=" + postgres.getPassword(),
                            "--spring.flyway.enabled=false",
                            "--spring.docker.compose.enabled=false",
                            "--logging.level.org.springframework.jdbc.core=WARN");
            phase("applicationStartup", start);
            try (var connection = context.getBean(DataSource.class).getConnection()) {
                assertEquals(postgres.getJdbcUrl(), connection.getMetaData().getURL(),
                        "Performance harness must use its isolated Testcontainer database");
                report.put("jdbcUrl", connection.getMetaData().getURL());
            }
            service = context.getBean(AccountService.class);
            assertThrows(jakarta.validation.ConstraintViolationException.class, () -> new AccountId(" "),
                    "The AspectJ profile must validate constructed value objects");
            store = context.getBean(EventStore.class);
            updater = context.getBean(ProjectionUpdater.class);
            rebuild = context.getBean(AccountSummaryRebuildService.class);
            jdbc = context.getBean(JdbcTemplate.class);
            transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            assertEquals(List.of("1", "2", "3", "4", "5"),
                    jdbc.queryForList("SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class));
            assertTrue(jdbc.queryForObject("SHOW server_version", String.class).startsWith("17."));
            report.put("postgresVersion", jdbc.queryForObject("SHOW server_version", String.class));

            start = System.nanoTime();
            Random random = new Random(SEED);
            for (int index = 0; index < 500; index++) {
                seedAccount(index, 50, random);
            }
            seedAccount(500, 1000, random);
            phase("seed26000Events", start);
            report.put("seededAccounts", 501);
            report.put("seededEvents", 26000);
            timedPhase("reconcileSeed", this::reconcile);

            timedPhase("rollbackAndSameStreamRace", this::checkRollbackAndRace);
            List<String> active = expected.values().stream().filter(row -> !row.archived)
                    .filter(row -> !row.name.equals("Generated-500"))
                    .map(row -> row.id).toList();
            List<String> regular = active.subList(0, 300);
            List<String> warmup = active.subList(300, 320);
            List<String> concurrent = active.subList(320, 328);
            String hot = knownId(500);
            timedPhase("warmup", () -> warmup(warmup, hot));

            if (Boolean.getBoolean("perf.jfr")) {
                recording = new Recording();
                recording.setName("ledger-performance");
                recording.start();
            }
            for (int round = 0; round < 3; round++) {
                measureRound(round, regular, hot);
            }
            concurrentThroughput = measureConcurrentWrites(concurrent);
            report.put("concurrentWritesPerSecond", concurrentThroughput);
            captureServiceCreatedAccounts();
            timedPhase("reconcileIncremental", this::reconcile);
            start = System.nanoTime();
            rebuild.rebuildAll();
            rebuildMs = elapsedMs(start);
            phases.put("explicitRebuild", rebuildMs);
            timedPhase("reconcileRebuild", this::reconcile);
            gateFailures = performanceLimitFailures(rebuildMs, concurrentThroughput);
            report.put("gateFailures", gateFailures);
            report.put("withinSelectedLimits", gateFailures.isEmpty());
            report.put("status", "completed");
        } catch (Exception failure) {
            report.put("status", "failed");
            report.put("failure", failure.toString());
            throw failure;
        } catch (Error failure) {
            report.put("status", "failed");
            report.put("failure", failure.toString());
            throw failure;
        } finally {
            if (recording != null) {
                recording.stop();
                recording.dump(output.resolve("ledger.jfr"));
                recording.close();
            }
            if (context != null) context.close();
            postgres.stop();
            report.put("rebuildMs", rebuildMs);
            report.put("concurrentWritesPerSecond", concurrentThroughput);
            Files.writeString(output.resolve("ledger.json"), new ObjectMapper().writeValueAsString(report));
            System.out.println("LEDGER PERFORMANCE REPORT " + output.resolve("ledger.json"));
            System.out.println("Phase durations (ms): " + phases);
            metrics.forEach((name, rounds) -> System.out.println(name + " round p95 (ms): "
                    + rounds.stream().map(round -> round.get("p95Ms")).toList()));
            System.out.println("Concurrent committed writes/s: " + concurrentThroughput);
        }
        if (gate) assertTrue(gateFailures.isEmpty(), String.join("; ", gateFailures));
    }

    private void seedAccount(int index, int eventCount, Random random) {
        String id = knownId(index);
        String type = index % 7 == 0 ? "CREDIT" : index % 3 == 0 ? "CASH" : "BANK";
        String currency = index % 4 == 0 ? "USD" : "VND";
        Expected row = new Expected(id, "Generated-" + index, type, currency);
        List<Event> events = new ArrayList<>(eventCount);
        events.add(new AccountCreated(eventId(index, 0), id, "ACCOUNT", BASE_TIME,
                row.name, type, currency));
        for (int position = 1; position < eventCount; position++) {
            LocalDateTime eventAt = BASE_TIME.plusMinutes(position * 11L);
            if (position == 25) {
                row.name = "Renamed-" + index;
                events.add(new AccountRenamed(eventId(index, position), id, "ACCOUNT", eventAt,
                        row.name, eventAt));
            } else if (index < 500 && index % 20 == 0 && position == eventCount - 1) {
                row.archived = true;
                events.add(new AccountArchived(eventId(index, position), id, "ACCOUNT", eventAt, eventAt));
            } else {
                LocalDateTime transactionAt = BASE_TIME.plusMinutes(random.nextInt(300_000));
                BigDecimal amount = position == 1 ? new BigDecimal(eventCount == 1000 ? "100000.00" : "10000.00")
                        : BigDecimal.valueOf(100 + random.nextInt(9900), 2);
                boolean income = position == 1 || position % 2 == 0;
                String category = income ? "SALARY" : "FOOD";
                String txId = id + "-tx-" + position;
                events.add(income
                        ? new IncomeRecorded(eventId(index, position), id, "ACCOUNT", eventAt, txId,
                                amount, "Generated income " + position, category, transactionAt)
                        : new ExpenseRecorded(eventId(index, position), id, "ACCOUNT", eventAt, txId,
                                amount, "Generated expense " + position, category, transactionAt));
                row.balance = income ? row.balance.add(amount) : row.balance.subtract(amount);
                row.transactionCount++;
                row.lastActivity = later(row.lastActivity, transactionAt);
            }
        }
        row.version = eventCount;
        transaction.executeWithoutResult(status -> store.append(id, 0, events).forEach(updater::onEvent));
        expected.put(id, row);
    }

    private void checkRollbackAndRace() throws Exception {
        seedAccount(501, 1, new Random(SEED + 501));
        String rollbackId = knownId(501);
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM projection_account_summary WHERE account_id = ?::uuid", rollbackId);
            service.handle(new RenameAccountCommand(rollbackId, "Must roll back"));
        }));
        assertEquals(1, store.loadStream(rollbackId).size());
        assertEquals("Generated-501", service.getAccount(rollbackId).getName());
        assertThrows(IllegalStateException.class, () -> service.handle(new RecordBalanceChangeCommand(
                knownId(0), BigDecimal.ONE, "Archived", "SALARY", BASE_TIME.plusDays(900))));

        seedAccount(502, 1, new Random(SEED + 502));
        String raceId = knownId(502);
        long version = store.getStreamVersion(raceId);
        CountDownLatch ready = new CountDownLatch(8);
        CountDownLatch start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(8);
        try {
            var futures = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (int contender = 0; contender < 8; contender++) {
                final int number = contender;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Race start timed out");
                    IncomeRecorded event = new IncomeRecorded(eventId(502, number + 1), raceId, "ACCOUNT",
                            BASE_TIME.plusDays(900), "race-" + number, BigDecimal.ONE, "Race", "SALARY",
                            BASE_TIME.plusDays(900));
                    try {
                        transaction.executeWithoutResult(status ->
                                store.append(raceId, version, List.of(event)).forEach(updater::onEvent));
                        return true;
                    } catch (OptimisticConcurrencyException conflict) {
                        return false;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            int wins = 0;
            for (var future : futures) if (future.get(30, TimeUnit.SECONDS)) wins++;
            assertEquals(1, wins, "Exactly one same-stream writer must commit");
            expected.get(raceId).applyWrite(BigDecimal.ONE, BASE_TIME.plusDays(900));
            assertEquals(2, store.loadStream(raceId).size());
        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }

    private void warmup(List<String> accounts, String hot) {
        for (int index = 0; index < 20; index++) {
            service.handle(new CreateAccountCommand("Perf-warmup-" + index, "BANK", "VND"));
            String id = accounts.get(index);
            LocalDateTime when = BASE_TIME.plusDays(800).plusMinutes(index);
            service.handle(new RecordBalanceChangeCommand(id, BigDecimal.ONE, "Warmup", "SALARY", when));
            expected.get(id).applyWrite(BigDecimal.ONE, when);
            service.listAccountSummaries();
        }
        service.getAccount(hot);
    }

    private void measureRound(int round, List<String> regular, String hot) {
        List<Long> created = new ArrayList<>(50);
        List<Long> writes = new ArrayList<>(100);
        List<Long> hotWrites = new ArrayList<>(30);
        List<Long> lists = new ArrayList<>(30);
        for (int index = 0; index < 50; index++) {
            String name = "Perf-created-" + round + "-" + index;
            created.add(measure(() -> service.handle(new CreateAccountCommand(name, "BANK", "VND"))));
        }
        for (int index = 0; index < 30; index++) {
            lists.add(measure(() -> assertTrue(service.listAccountSummaries().size() >= 501)));
        }
        for (int index = 0; index < 100; index++) {
            String id = regular.get(round * 100 + index);
            BigDecimal amount = index % 2 == 0 ? new BigDecimal("10.25") : new BigDecimal("-5.10");
            LocalDateTime when = BASE_TIME.plusDays(1000).plusMinutes(round * 100L + index);
            writes.add(measure(() -> service.handle(new RecordBalanceChangeCommand(id, amount,
                    "Measured regular", amount.signum() > 0 ? "SALARY" : "FOOD", when))));
            expected.get(id).applyWrite(amount, when);
        }
        for (int index = 0; index < 30; index++) {
            BigDecimal amount = index % 2 == 0 ? new BigDecimal("10.25") : new BigDecimal("-5.10");
            LocalDateTime when = BASE_TIME.plusDays(1100).plusMinutes(round * 30L + index);
            hotWrites.add(measure(() -> service.handle(new RecordBalanceChangeCommand(hot, amount,
                    "Measured hot", amount.signum() > 0 ? "SALARY" : "FOOD", when))));
            expected.get(hot).applyWrite(amount, when);
        }
        addMetric("create", created);
        addMetric("regularWrite", writes);
        addMetric("hotWrite", hotWrites);
        addMetric("list", lists);
    }

    private double measureConcurrentWrites(List<String> accounts) throws Exception {
        CountDownLatch ready = new CountDownLatch(8);
        CountDownLatch start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(8);
        try {
            var futures = new ArrayList<java.util.concurrent.Future<?>>();
            for (int worker = 0; worker < 8; worker++) {
                String id = accounts.get(worker);
                final int number = worker;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Writer start timed out");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                    for (int write = 0; write < 25; write++) {
                        service.handle(new RecordBalanceChangeCommand(id, BigDecimal.ONE,
                                "Concurrent", "SALARY", BASE_TIME.plusDays(1200).plusMinutes(number * 25L + write)));
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            long began = System.nanoTime();
            start.countDown();
            for (var future : futures) future.get(120, TimeUnit.SECONDS);
            double seconds = (System.nanoTime() - began) / 1_000_000_000.0;
            for (int worker = 0; worker < 8; worker++) {
                String id = accounts.get(worker);
                for (int write = 0; write < 25; write++) {
                    expected.get(id).applyWrite(BigDecimal.ONE,
                            BASE_TIME.plusDays(1200).plusMinutes(worker * 25L + write));
                }
            }
            phases.put("concurrent200Writes", seconds * 1000);
            return 200 / seconds;
        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }

    private void captureServiceCreatedAccounts() {
        for (String id : store.listAggregateIds("ACCOUNT")) {
            if (expected.containsKey(id)) continue;
            List<RecordedEvent> stream = store.loadStream(id);
            AccountCreated created = assertInstanceOf(AccountCreated.class, stream.getFirst().event());
            assertTrue(created.name().startsWith("Perf-"), "Unexpected account stream " + id);
            Expected row = new Expected(id, created.name(), created.accountType(), created.currency());
            row.version = 1;
            expected.put(id, row);
        }
    }

    private void reconcile() {
        List<String> ids = store.listAggregateIds("ACCOUNT");
        assertEquals(expected.size(), ids.size(), "Account stream count");
        List<AccountSummary> summaries = service.listAccountSummaries();
        assertEquals(expected.size(), summaries.size(), "Projection row count");
        Map<String, AccountSummary> byId = new LinkedHashMap<>();
        for (AccountSummary summary : summaries) assertNull(byId.put(summary.id(), summary), "Duplicate summary");
        Map<String, Position> positions = new LinkedHashMap<>();
        jdbc.query("SELECT account_id, last_stream_version, last_event_id FROM projection_account_summary", (RowCallbackHandler) rs ->
                positions.put(rs.getObject(1, UUID.class).toString(),
                        new Position(rs.getLong(2), rs.getObject(3, UUID.class))));
        long expectedEventCount = expected.values().stream().mapToLong(row -> row.version).sum();
        assertEquals(expectedEventCount, jdbc.queryForObject("SELECT COUNT(*) FROM events", Long.class));
        assertEquals(0L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT stream_version,
                           ROW_NUMBER() OVER (PARTITION BY aggregate_id ORDER BY stream_version) AS ordinal
                    FROM events
                ) ordered WHERE stream_version <> ordinal
                """, Long.class));
        assertEquals(expectedEventCount, jdbc.queryForObject("SELECT COUNT(DISTINCT id) FROM events", Long.class));
        for (Expected row : expected.values()) {
            List<RecordedEvent> stream = store.loadStream(row.id);
            assertEquals(row.version, stream.size(), "Stream length for " + row.id);
            AccountAggregate aggregate = AccountAggregate.forRehydration();
            aggregate.rehydrate(stream);
            AccountSummary replayed = AccountSummary.from(aggregate);
            AccountSummary projected = byId.get(row.id);
            assertNotNull(projected, "Missing projection for " + row.id);
            Position position = positions.get(row.id);
            assertEquals(row.version, position.streamVersion());
            assertEquals(stream.getLast().event().eventId(), position.eventId());
            assertEquals(row.name, projected.name());
            assertEquals(row.type, projected.type());
            assertEquals(row.currency, projected.currency());
            assertEquals(0, row.balance.compareTo(projected.balance()));
            assertEquals(row.transactionCount, projected.transactionCount());
            assertEquals(row.archived, projected.archived());
            assertEquals(row.lastActivity == null ? null : row.lastActivity.toString(), projected.lastActivityAt());
            assertEquals(replayed.name(), projected.name());
            assertEquals(replayed.archived(), projected.archived());
            assertEquals(replayed.transactionCount(), projected.transactionCount());
            assertEquals(replayed.lastActivityAt(), projected.lastActivityAt());
            assertEquals(0, replayed.balance().compareTo(projected.balance()));
        }
    }

    private List<String> performanceLimitFailures(double rebuildMs, double concurrentThroughput) {
        List<String> failures = new ArrayList<>();
        checkP95(failures, "create", 150);
        checkP95(failures, "regularWrite", 250);
        checkP95(failures, "hotWrite", 750);
        checkP95(failures, "list", 250);
        if (rebuildMs > 60_000) failures.add("rebuild " + rebuildMs + " ms > 60000 ms");
        if (concurrentThroughput < 30) failures.add("concurrent throughput " + concurrentThroughput + " < 30 writes/s");
        return failures;
    }

    private void checkP95(List<String> failures, String metric, double limit) {
        List<Double> values = metrics.get(metric).stream()
                .map(round -> ((Number) round.get("p95Ms")).doubleValue()).sorted().toList();
        assertEquals(3, values.size());
        double median = values.get(1);
        if (median > limit) failures.add(metric + " median round p95 " + median + " ms > " + limit + " ms");
    }

    private void addMetric(String name, List<Long> samples) {
        long[] sorted = samples.stream().mapToLong(Long::longValue).sorted().toArray();
        long total = Arrays.stream(sorted).sum();
        Map<String, Object> statistics = new LinkedHashMap<>();
        statistics.put("count", sorted.length);
        statistics.put("p50Ms", percentile(sorted, 0.50));
        statistics.put("p95Ms", percentile(sorted, 0.95));
        statistics.put("p99Ms", percentile(sorted, 0.99));
        statistics.put("maxMs", sorted[sorted.length - 1] / 1_000_000.0);
        statistics.put("throughputPerSecond", sorted.length / (total / 1_000_000_000.0));
        metrics.computeIfAbsent(name, ignored -> new ArrayList<>()).add(statistics);
    }

    private static double percentile(long[] sorted, double fraction) {
        int index = Math.max(0, (int) Math.ceil(sorted.length * fraction) - 1);
        return sorted[index] / 1_000_000.0;
    }

    private static long measure(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return System.nanoTime() - start;
    }

    private void timedPhase(String name, ThrowingRunnable action) throws Exception {
        long start = System.nanoTime();
        action.run();
        phase(name, start);
    }

    private void phase(String name, long started) {
        phases.put(name, elapsedMs(started));
    }

    private static double elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000.0;
    }

    private static LocalDateTime later(LocalDateTime first, LocalDateTime second) {
        return first == null || second.isAfter(first) ? second : first;
    }

    private static String knownId(int index) {
        return UUID.nameUUIDFromBytes(("ledger-account-" + SEED + "-" + index)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static UUID eventId(int index, int position) {
        return UUID.nameUUIDFromBytes(("ledger-event-" + SEED + "-" + index + "-" + position)
                .getBytes(StandardCharsets.UTF_8));
    }

    private static long physicalMemoryBytes() {
        Path memInfo = Path.of("/proc/meminfo");
        if (Files.isReadable(memInfo)) {
            try {
                for (String line : Files.readAllLines(memInfo)) {
                    if (line.startsWith("MemTotal:")) {
                        return Long.parseLong(line.replaceAll("[^0-9]", "")) * 1024;
                    }
                }
            } catch (Exception ignored) {
                // Fall back to the JVM operating-system bean.
            }
        }
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            return os.getTotalMemorySize();
        }
        return 0;
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private record Position(long streamVersion, UUID eventId) {
    }

    private static final class Expected {
        final String id;
        final String type;
        final String currency;
        String name;
        BigDecimal balance = BigDecimal.ZERO;
        int transactionCount;
        boolean archived;
        long version;
        LocalDateTime lastActivity;

        Expected(String id, String name, String type, String currency) {
            this.id = id;
            this.name = name;
            this.type = type;
            this.currency = currency;
        }

        void applyWrite(BigDecimal signedAmount, LocalDateTime occurredAt) {
            balance = balance.add(signedAmount);
            transactionCount++;
            version++;
            lastActivity = later(lastActivity, occurredAt);
        }
    }
}

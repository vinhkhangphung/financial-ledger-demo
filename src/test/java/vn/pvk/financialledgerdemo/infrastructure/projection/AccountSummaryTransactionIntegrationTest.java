package vn.pvk.financialledgerdemo.infrastructure.projection;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.pvk.financialledgerdemo.testsupport.PostgresIntegrationTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RenameAccountCommand;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

@PostgresIntegrationTest
class AccountSummaryTransactionIntegrationTest {
    @Autowired AccountService accountService;
    @Autowired AccountSummaryRepository repository;
    @Autowired AccountSummaryRebuildService rebuildService;
    @Autowired EventStore eventStore;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    @Test
    void projectionFailureRollsBackAppendedEvent() {
        String name = "Rollback-" + UUID.randomUUID();
        accountService.handle(new CreateAccountCommand(name, "BANK", "VND"));
        String id = findId(name);
        try {
            TransactionTemplate transaction = new TransactionTemplate(transactionManager);
            assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
                jdbc.update("DELETE FROM projection_account_summary WHERE account_id = ?::uuid", id);
                accountService.handle(new RenameAccountCommand(id, "Should roll back"));
            }));
            assertEquals(1, eventStore.loadStream(id).size());
            assertEquals(name, accountService.getAccount(id).getName());
            assertEquals(name, repository.findAll().stream().filter(row -> id.equals(row.id())).findFirst().orElseThrow().name());
        } finally {
            deleteAccount(id);
        }
    }

    @Test
    void onlineRebuildBlocksAConcurrentWriterUntilCommit() throws Exception {
        String name = "After-rebuild-" + UUID.randomUUID();
        CountDownLatch rebuilt = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch writerStarted = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        String id = null;
        try {
            var rebuild = workers.submit(() -> {
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                    rebuildService.rebuildAll();
                    rebuilt.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting to release rebuild transaction");
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                });
            });
            assertTrue(rebuilt.await(5, TimeUnit.SECONDS));
            var writer = workers.submit(() -> {
                writerStarted.countDown();
                accountService.handle(new CreateAccountCommand(name, "BANK", "VND"));
            });
            assertTrue(writerStarted.await(5, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> writer.get(250, TimeUnit.MILLISECONDS));
            release.countDown();
            rebuild.get(5, TimeUnit.SECONDS);
            writer.get(5, TimeUnit.SECONDS);
            id = findId(name);
            assertEquals(1, eventStore.loadStream(id).size());
        } finally {
            release.countDown();
            workers.shutdownNow();
            if (id != null) {
                deleteAccount(id);
            }
        }
    }

    private String findId(String name) {
        return repository.findAll().stream().filter(row -> name.equals(row.name())).findFirst().orElseThrow().id();
    }

    private void deleteAccount(String id) {
        jdbc.update("DELETE FROM projection_account_summary WHERE account_id = ?::uuid", id);
        jdbc.update("DELETE FROM events WHERE aggregate_id = ?::uuid", id);
    }
}

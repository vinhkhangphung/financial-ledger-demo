package vn.pvk.financialledgerdemo.infrastructure.eventstore;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Shared appends may run concurrently; an exclusive rebuild waits for them and blocks new appends. */
@Component
@RequiredArgsConstructor
public class ProjectionRebuildLock {
    private static final long LOCK_KEY = 0x464C50524F4A0001L;

    private final JdbcTemplate jdbcTemplate;

    public void forAppend() {
        requireTransaction();
        jdbcTemplate.execute("SELECT pg_advisory_xact_lock_shared(" + LOCK_KEY + ")");
    }

    public void forRebuild() {
        requireTransaction();
        jdbcTemplate.execute("SELECT pg_advisory_xact_lock(" + LOCK_KEY + ")");
    }

    private static void requireTransaction() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Projection advisory lock requires an active transaction");
        }
    }
}

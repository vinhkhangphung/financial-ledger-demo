package vn.pvk.financialledgerdemo.infrastructure.projection;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AccountSummaryRepository {

    private static final RowMapper<AccountSummaryProjectionRow> ROW_MAPPER = (rs, rowNum) ->
            new AccountSummaryProjectionRow(
                    rs.getObject("account_id", UUID.class).toString(),
                    rs.getString("name"),
                    rs.getString("account_type"),
                    rs.getString("currency"),
                    rs.getBigDecimal("current_balance"),
                    rs.getInt("transaction_count"),
                    rs.getObject("last_activity_at", LocalDateTime.class),
                    rs.getBoolean("archived"),
                    rs.getObject("created_at", LocalDateTime.class),
                    rs.getLong("last_stream_version"),
                    rs.getObject("last_event_id", UUID.class));

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public List<AccountSummary> findAll() {
        return jdbcTemplate.query("SELECT * FROM projection_account_summary ORDER BY created_at, account_id", ROW_MAPPER)
                .stream().map(AccountSummaryProjectionRow::summary).toList();
    }

    Optional<AccountSummaryProjectionRow> findForUpdate(String accountId) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("accountId", accountId);
        return jdbcTemplate.query("""
                SELECT * FROM projection_account_summary
                WHERE account_id = CAST(:accountId AS uuid)
                FOR UPDATE
                """, params, ROW_MAPPER).stream().findFirst();
    }

    Optional<UUID> storedEventId(String accountId, long streamVersion) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("accountId", accountId)
                .addValue("streamVersion", streamVersion);
        return jdbcTemplate.queryForList("""
                SELECT id FROM events
                WHERE aggregate_id = CAST(:accountId AS uuid) AND stream_version = :streamVersion
                """, params, UUID.class).stream().findFirst();
    }

    void insert(AccountSummaryProjectionRow row) {
        jdbcTemplate.update("""
                INSERT INTO projection_account_summary
                    (account_id, name, account_type, currency, current_balance, transaction_count,
                     last_activity_at, archived, created_at, last_stream_version, last_event_id)
                VALUES (CAST(:accountId AS uuid), :name, :accountType, :currency, :balance, :transactionCount,
                        :lastActivityAt, :archived, :createdAt, :lastStreamVersion, :lastEventId)
                """, params(row));
    }

    void update(AccountSummaryProjectionRow row, long expectedPreviousVersion) {
        MapSqlParameterSource params = params(row).addValue("expectedPreviousVersion", expectedPreviousVersion);
        int changed = jdbcTemplate.update("""
                UPDATE projection_account_summary
                SET name = :name, account_type = :accountType, currency = :currency,
                    current_balance = :balance, transaction_count = :transactionCount,
                    last_activity_at = :lastActivityAt, archived = :archived,
                    last_stream_version = :lastStreamVersion, last_event_id = :lastEventId
                WHERE account_id = CAST(:accountId AS uuid) AND last_stream_version = :expectedPreviousVersion
                """, params);
        if (changed != 1) {
            throw new IllegalStateException("Projection version changed for account " + row.accountId());
        }
    }

    void deleteAll() {
        jdbcTemplate.getJdbcTemplate().update("DELETE FROM projection_account_summary");
    }

    private static MapSqlParameterSource params(AccountSummaryProjectionRow row) {
        return new MapSqlParameterSource()
                .addValue("accountId", row.accountId())
                .addValue("name", row.name())
                .addValue("accountType", row.accountType())
                .addValue("currency", row.currency())
                .addValue("balance", row.balance())
                .addValue("transactionCount", row.transactionCount())
                .addValue("lastActivityAt", row.lastActivityAt())
                .addValue("archived", row.archived())
                .addValue("createdAt", row.createdAt())
                .addValue("lastStreamVersion", row.lastStreamVersion())
                .addValue("lastEventId", row.lastEventId());
    }
}

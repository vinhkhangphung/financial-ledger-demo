package vn.pvk.financialledgerdemo.infrastructure.projection;

import vn.pvk.financialledgerdemo.application.dto.AccountSummary;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

record AccountSummaryProjectionRow(String accountId, String name, String accountType, String currency,
                                   BigDecimal balance, int transactionCount, LocalDateTime lastActivityAt,
                                   boolean archived, LocalDateTime createdAt, long lastStreamVersion,
                                   UUID lastEventId) {

    AccountSummary summary() {
        return new AccountSummary(accountId, name, accountType, currency, balance, transactionCount,
                lastActivityAt == null ? null : lastActivityAt.toString(), archived);
    }
}

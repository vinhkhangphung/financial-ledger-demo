package vn.pvk.financialledgerdemo.application.dto;

import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.domain.aggregate.TransactionRecord;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public record AccountSummary(String id, String name, String type, String currency,
                             BigDecimal balance, int transactionCount,
                             String lastActivityAt, boolean archived) {

    public static AccountSummary from(AccountAggregate aggregate) {
        String lastActivity = aggregate.getTransactions().values().stream()
                .map(TransactionRecord::occurredAt)
                .max(LocalDateTime::compareTo)
                .map(timestamp -> timestamp.truncatedTo(ChronoUnit.MICROS))
                .map(LocalDateTime::toString)
                .orElse(null);
        return new AccountSummary(
                aggregate.getAccountId().value(),
                aggregate.getName(),
                aggregate.getAccountType().name(),
                aggregate.getCurrency(),
                aggregate.getBalance(),
                aggregate.getTransactions().size(),
                lastActivity,
                aggregate.isArchived()
        );
    }
}

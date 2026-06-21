package vn.pvk.financialledgerdemo.application.command;

import java.math.BigDecimal;
import java.time.Instant;

public record RecordBalanceChangeCommand(String accountId, BigDecimal amount, String description, String category,
                                         Instant occurredAt) {
}

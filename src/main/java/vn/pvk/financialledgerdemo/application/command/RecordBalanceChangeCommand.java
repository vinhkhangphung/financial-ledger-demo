package vn.pvk.financialledgerdemo.application.command;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RecordBalanceChangeCommand(String accountId, BigDecimal amount, String description, String category,
                                         LocalDateTime occurredAt) {
}

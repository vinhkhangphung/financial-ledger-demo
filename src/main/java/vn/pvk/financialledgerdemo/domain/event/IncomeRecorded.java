package vn.pvk.financialledgerdemo.domain.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record IncomeRecorded(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        LocalDateTime occurredAt,
        String transactionId,
        BigDecimal amount,
        String description,
        String category,
        LocalDateTime transactionOccurredAt) implements Event {
}

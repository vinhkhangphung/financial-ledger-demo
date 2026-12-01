package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionCategorized(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        LocalDateTime occurredAt,
        String transactionId,
        String category,
        LocalDateTime changedAt) implements Event {
}

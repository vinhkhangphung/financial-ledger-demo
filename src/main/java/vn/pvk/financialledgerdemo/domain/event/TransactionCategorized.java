package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionCategorized(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        LocalDateTime occurredAt,
        String transactionId,
        String category,
        LocalDateTime changedAt, Long version) implements Event {

    public static final String EVENT_TYPE = "TransactionCategorized";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

package vn.pvk.financialledgerdemo.domain.event;

import java.time.Instant;
import java.util.UUID;

public record TransactionCategorized(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        Instant occurredAt,
        String transactionId,
        String category,
        Instant changedAt, Long version) implements Event {

    public static final String EVENT_TYPE = "TransactionCategorized";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

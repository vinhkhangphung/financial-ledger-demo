package vn.pvk.financialledgerdemo.domain.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExpenseRecorded(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        Instant occurredAt,
        String transactionId,
        BigDecimal amount,
        String description,
        String category,
        Instant transactionOccurredAt, Long version) implements Event {

    public static final String EVENT_TYPE = "ExpenseRecorded";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

package vn.pvk.financialledgerdemo.domain.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferRecorded(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        Instant occurredAt,
        String transactionId,
        String fromAccountId,
        String toAccountId,
        BigDecimal amount,
        String description,
        Instant transactionOccurredAt, Long version) implements Event {

    public static final String EVENT_TYPE = "TransferRecorded";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

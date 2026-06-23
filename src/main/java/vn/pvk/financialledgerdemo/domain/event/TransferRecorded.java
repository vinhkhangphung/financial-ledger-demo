package vn.pvk.financialledgerdemo.domain.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransferRecorded(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        LocalDateTime occurredAt,
        String transactionId,
        String fromAccountId,
        String toAccountId,
        BigDecimal amount,
        String description,
        LocalDateTime transactionOccurredAt, Long version) implements Event {

    public static final String EVENT_TYPE = "TransferRecorded";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

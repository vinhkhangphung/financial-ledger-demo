package vn.pvk.financialledgerdemo.domain.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record ExpenseRecorded(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        LocalDateTime occurredAt,
        String transactionId,
        BigDecimal amount,
        String description,
        String category,
        LocalDateTime transactionOccurredAt, Long version) implements Event {

    public static final String EVENT_TYPE = "ExpenseRecorded";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

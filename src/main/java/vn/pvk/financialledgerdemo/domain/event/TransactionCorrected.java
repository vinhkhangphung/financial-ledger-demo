package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionCorrected(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        LocalDateTime occurredAt,
        String originalTransactionId,
        String correctionTransactionId,
        String correctedFields,
        LocalDateTime correctedAt, Long version) implements Event {

    public static final String EVENT_TYPE = "TransactionCorrected";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

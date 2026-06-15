package vn.pvk.financialledgerdemo.domain.event;

import java.time.Instant;
import java.util.UUID;

public record TransactionCorrected(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        Instant occurredAt,
        String originalTransactionId,
        String correctionTransactionId,
        String correctedFields,
        Instant correctedAt, Long version) implements Event {

    public static final String EVENT_TYPE = "TransactionCorrected";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

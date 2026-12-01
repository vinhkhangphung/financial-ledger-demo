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
}

package vn.pvk.financialledgerdemo.infrastructure.model;

import java.time.LocalDateTime;
import java.util.UUID;

public record StoredEvent(
        UUID id,
        UUID aggregateId,
        String aggregateType,
        String eventType,
        int eventVersion,
        long streamVersion,
        String payload,
        UUID correlationId,
        UUID causationId,
        String userId,
        LocalDateTime occurredAt,
        LocalDateTime recordedAt) {
}

package vn.pvk.financialledgerdemo.infrastructure.model;

import java.time.Instant;
import java.util.UUID;

public record StoredEvent(
        UUID id,
        UUID aggregateId,
        String aggregateType,
        String eventType,
        int eventVersion,
        long version,
        String payload,
        UUID correlationId,
        UUID causationId,
        String userId,
        Instant occurredAt,
        Instant recordedAt) {
}

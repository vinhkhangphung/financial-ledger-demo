package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record AccountRenamed(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        LocalDateTime occurredAt,
        String newName,
        LocalDateTime changedAt) implements Event {
}

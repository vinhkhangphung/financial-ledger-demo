package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record AccountArchived(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        LocalDateTime occurredAt,
        LocalDateTime archivedAt) implements Event {
}

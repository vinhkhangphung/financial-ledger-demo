package vn.pvk.financialledgerdemo.domain.event;

import java.time.Instant;
import java.util.UUID;

public record AccountArchived(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        Instant occurredAt,
        Instant archivedAt, Long version) implements Event {

    public static final String EVENT_TYPE = "AccountArchived";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

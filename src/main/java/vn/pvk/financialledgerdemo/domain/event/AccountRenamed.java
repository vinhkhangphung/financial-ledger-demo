package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record AccountRenamed(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        LocalDateTime occurredAt,
        String newName,
        LocalDateTime changedAt, Long version) implements Event {

    public static final String EVENT_TYPE = "AccountRenamed";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

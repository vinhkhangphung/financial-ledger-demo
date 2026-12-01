package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record LegacyNamedEvent(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        LocalDateTime occurredAt,
        Long version) implements Event {

    public static final String EVENT_TYPE = "LegacyName";
}

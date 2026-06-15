package vn.pvk.financialledgerdemo.domain.event;

import java.time.Instant;
import java.util.UUID;

public record AccountCreated(
        UUID eventId,
        String aggregateId,
        String aggregateType,
        Long aggregateVersion,
        Instant occurredAt,
        String name,
        String accountType,
        String currency, Long version) implements Event {

    public static final String EVENT_TYPE = "AccountCreated";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}

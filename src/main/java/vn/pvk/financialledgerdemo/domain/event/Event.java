package vn.pvk.financialledgerdemo.domain.event;

import java.time.Instant;
import java.util.UUID;

public interface Event {
    UUID eventId();
    String aggregateId();
    String aggregateType();
    Long aggregateVersion();
    String eventType();
    Instant occurredAt();
    Long version();
}

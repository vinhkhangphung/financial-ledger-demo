package vn.pvk.financialledgerdemo.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public interface Event {
    UUID eventId();
    String aggregateId();
    String aggregateType();
    Long aggregateVersion();
    String eventType();
    LocalDateTime occurredAt();
    Long version();
}

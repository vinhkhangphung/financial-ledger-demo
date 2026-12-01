package vn.pvk.financialledgerdemo.domain.event;

import java.util.Objects;

/** An event together with its authoritative position in one aggregate stream. */
public record RecordedEvent(Event event, long streamVersion) {
    public RecordedEvent {
        Objects.requireNonNull(event, "event");
        if (streamVersion < 1) {
            throw new IllegalArgumentException("Stream version must be positive");
        }
    }
}

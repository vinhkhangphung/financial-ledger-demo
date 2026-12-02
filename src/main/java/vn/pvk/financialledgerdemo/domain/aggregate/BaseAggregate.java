package vn.pvk.financialledgerdemo.domain.aggregate;

import vn.pvk.financialledgerdemo.domain.aggregate.eventhandler.EventHandlerDispatcher;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;

import java.util.List;
import java.util.Objects;

public abstract sealed class BaseAggregate permits AccountAggregate {
    private long committedVersion = 0L;
    private boolean fresh = true;

    protected BaseAggregate() {
        EventHandlerDispatcher.validate(getClass().asSubclass(BaseAggregate.class));
    }

    public long getCommittedVersion() {
        return committedVersion;
    }

    public void rehydrate(List<RecordedEvent> events) {
        if (!fresh) {
            throw new IllegalStateException("Aggregate must be fresh before replay");
        }
        if (events == null || events.isEmpty()) {
            return;
        }
        RecordedEvent first = Objects.requireNonNull(events.getFirst(), "recorded event");
        String aggregateId = first.event().aggregateId();
        if (aggregateId == null || aggregateId.isBlank()) {
            throw new IllegalStateException("Replayed events must have an aggregate ID");
        }
        for (int index = 0; index < events.size(); index++) {
            RecordedEvent entry = Objects.requireNonNull(events.get(index), "recorded event");
            if (entry.streamVersion() != index + 1L) {
                throw new IllegalStateException("Expected stream version " + (index + 1L)
                        + " but found " + entry.streamVersion());
            }
            if (!aggregateId.equals(entry.event().aggregateId())) {
                throw new IllegalStateException("Mixed aggregate IDs in replay stream");
            }
        }
        fresh = false;
        for (RecordedEvent entry : events) {
            EventHandlerDispatcher.dispatch(this, entry.event());
            this.committedVersion = entry.streamVersion();
        }
    }

    protected void apply(Event event) {
        fresh = false;
        EventHandlerDispatcher.dispatch(this, event);
    }
}

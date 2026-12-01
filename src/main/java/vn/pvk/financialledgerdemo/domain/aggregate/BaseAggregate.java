package vn.pvk.financialledgerdemo.domain.aggregate;

import lombok.Getter;
import vn.pvk.financialledgerdemo.domain.aggregate.eventhandler.EventHandlerDispatcher;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;

import java.util.List;
import java.util.Objects;

@Getter
public abstract sealed class BaseAggregate permits AccountAggregate {
    Long version = 0L;

    protected BaseAggregate() {
        EventHandlerDispatcher.validate(getClass().asSubclass(BaseAggregate.class));
    }

    public void rehydrate(List<RecordedEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        if (version != 0L) {
            throw new IllegalStateException("Aggregate must be fresh before replay");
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
        for (RecordedEvent entry : events) {
            EventHandlerDispatcher.dispatch(this, entry.event());
            this.version = entry.streamVersion();
        }
    }

    protected void apply(Event event) {
        EventHandlerDispatcher.dispatch(this, event);
        this.version++;
    }
}

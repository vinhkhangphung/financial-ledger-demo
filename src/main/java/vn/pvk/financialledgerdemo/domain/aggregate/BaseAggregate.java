package vn.pvk.financialledgerdemo.domain.aggregate;

import lombok.Getter;
import vn.pvk.financialledgerdemo.domain.aggregate.eventhandler.EventHandlerRegistry;
import vn.pvk.financialledgerdemo.domain.event.Event;

import java.util.ArrayList;
import java.util.List;

@Getter
public abstract sealed class BaseAggregate permits AccountAggregate {
    Long version = 0L;

    private final EventHandlerRegistry handlerRegistry = new EventHandlerRegistry();
    private final List<Event> uncommittedEvents = new ArrayList<>();

    public void rehydrate(List<Event> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        events.forEach(this::mutate);
    }

    private void mutate(Event event) {
        handlerRegistry.dispatch(event);
        this.version = event.version();
    }

    @SuppressWarnings("unchecked")
    protected <E extends Event> void applyAndCollect(E event) {
        handlerRegistry.dispatch(event);
        this.version++;
        uncommittedEvents.add(event);
    }

    public List<Event> getUncommittedEvents() {
        return List.copyOf(uncommittedEvents);
    }

    public void markEventsCommitted() {
        uncommittedEvents.clear();
    }

    protected BaseAggregate() {
        registerHandlers(handlerRegistry);
    }

    protected abstract void registerHandlers(EventHandlerRegistry registry);
}

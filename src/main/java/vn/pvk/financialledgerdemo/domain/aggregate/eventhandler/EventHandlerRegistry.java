package vn.pvk.financialledgerdemo.domain.aggregate.eventhandler;

import vn.pvk.financialledgerdemo.domain.event.Event;

import java.util.LinkedHashMap;
import java.util.Map;

public class EventHandlerRegistry {

    private final Map<Class<?>, LedgerEventHandler<Event>> handlers = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public <E extends Event> void register(Class<E> eventType, LedgerEventHandler<E> handler) {
        handlers.put(eventType, (LedgerEventHandler<Event>) handler);
    }

    public void dispatch(Event event) {
        var handler = handlers.get(event.getClass());
        if (handler == null) {
            throw new IllegalStateException(
                    "No handler registered for event: " + event.getClass().getSimpleName()
            );
        }
        handler.apply(event);
    }

    public boolean canHandle(Class<? extends Event> eventType) {
        return handlers.containsKey(eventType);
    }
}

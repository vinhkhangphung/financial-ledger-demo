package vn.pvk.financialledgerdemo.domain.event;

import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

import java.util.HashMap;
import java.util.Map;

public final class EventTypeResolver {

    private static final Map<String, Class<? extends Event>> EVENT_TYPES = discoverEventTypes();

    private EventTypeResolver() {
    }

    public static Class<? extends Event> resolve(String eventType) {
        if (eventType == null) {
            throw new IllegalArgumentException("Unknown event type: null");
        }
        Class<? extends Event> eventClass = EVENT_TYPES.get(eventType);
        if (eventClass == null) {
            throw new IllegalArgumentException("Unknown event type: " + eventType);
        }
        return eventClass;
    }

    private static Map<String, Class<? extends Event>> discoverEventTypes() {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(Event.class));

        Map<String, Class<? extends Event>> eventTypes = new HashMap<>();
        for (var candidate : scanner.findCandidateComponents(Event.class.getPackageName())) {
            String className = candidate.getBeanClassName();
            try {
                Class<?> type = Class.forName(className, false, Event.class.getClassLoader());
                Class<? extends Event> eventClass = type.asSubclass(Event.class);
                String eventType = Event.EVENT_TYPE.get(eventClass);
                Class<? extends Event> previous = eventTypes.putIfAbsent(eventType, eventClass);
                if (previous != null) {
                    throw new IllegalStateException("Duplicate event type '" + eventType + "' on "
                            + previous.getName() + " and " + eventClass.getName());
                }
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("Cannot register event class " + className, e);
            }
        }
        return Map.copyOf(eventTypes);
    }
}

package vn.pvk.financialledgerdemo.domain.event;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.UUID;

public interface Event {
    ClassValue<String> EVENT_TYPE = new ClassValue<>() {
        private static String EVENT_TYPE_FIELD_NAME = "EVENT_TYPE";

        @Override
        protected String computeValue(Class<?> type) {
            if (!Event.class.isAssignableFrom(type)) {
                throw new IllegalArgumentException(type.getName() + " does not implement Event");
            }

            try {
                Field override = type.getDeclaredField(EVENT_TYPE_FIELD_NAME);
                int modifiers = override.getModifiers();
                if (override.getType() != String.class || !Modifier.isPublic(modifiers)
                        || !Modifier.isStatic(modifiers) || !Modifier.isFinal(modifiers)) {
                    throw new IllegalStateException(type.getName() + ".EVENT_TYPE must be a public static final String");
                }
                String eventType = (String) override.get(null);
                if (eventType == null || eventType.isBlank()) {
                    throw new IllegalStateException(type.getName() + ".EVENT_TYPE must not be blank");
                }
                return eventType;
            } catch (NoSuchFieldException ignored) {
                String eventType = type.getSimpleName();
                if (eventType.isBlank()) {
                    throw new IllegalStateException("Event class must have a simple name: " + type.getName());
                }
                return eventType;
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot read event type from " + type.getName(), e);
            }
        }
    };

    UUID eventId();
    String aggregateId();
    String aggregateType();
    Long aggregateVersion();

    default String eventType() {
        return EVENT_TYPE.get(getClass());
    }

    LocalDateTime occurredAt();
    Long version();
}

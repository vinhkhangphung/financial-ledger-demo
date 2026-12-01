package vn.pvk.financialledgerdemo.domain.aggregate.eventhandler;

import org.jspecify.annotations.NonNull;
import vn.pvk.financialledgerdemo.domain.aggregate.BaseAggregate;
import vn.pvk.financialledgerdemo.domain.event.Event;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

public final class EventHandlerDispatcher {

    private static final ClassValue<Map<Class<? extends Event>, Method>> HANDLERS = new ClassValue<>() {
        @Override
        protected Map<Class<? extends Event>, Method> computeValue(@NonNull Class<?> aggregateType) {
            return scanHandlers(aggregateType);
        }
    };

    private EventHandlerDispatcher() {
    }

    public static void validate(Class<? extends BaseAggregate> aggregateType) {
        HANDLERS.get(aggregateType);
    }

    public static void dispatch(BaseAggregate aggregate, Event event) {
        if (event == null) {
            throw new IllegalArgumentException("Event must not be null");
        }
        Method handler = HANDLERS.get(aggregate.getClass()).get(event.getClass());
        if (handler == null) {
            throw new IllegalStateException("No event sourcing handler for " + event.getClass().getName()
                    + " on " + aggregate.getClass().getName());
        }
        try {
            handler.invoke(aggregate, event);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot invoke event sourcing handler " + handler, e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Event sourcing handler failed: " + handler, cause);
        }
    }

    static Map<Class<? extends Event>, Method> scanHandlers(Class<?> aggregateType) {
        Map<Class<? extends Event>, Method> handlers = new HashMap<>();
        for (Class<?> type = aggregateType; type != null && type != BaseAggregate.class; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(EventSourcingHandler.class)) {
                    continue;
                }
                if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != void.class
                        || method.getParameterCount() != 1) {
                    throw new IllegalStateException("Invalid event sourcing handler signature: " + method);
                }
                Class<?> parameterType = method.getParameterTypes()[0];
                if (!Event.class.isAssignableFrom(parameterType) || parameterType.isInterface()
                        || Modifier.isAbstract(parameterType.getModifiers())) {
                    throw new IllegalStateException("Event sourcing handler must accept one concrete Event: " + method);
                }
                if (!method.trySetAccessible()) {
                    throw new IllegalStateException("Cannot access event sourcing handler: " + method);
                }
                Class<? extends Event> eventType = parameterType.asSubclass(Event.class);
                Method previous = handlers.putIfAbsent(eventType, method);
                if (previous != null) {
                    throw new IllegalStateException("Duplicate event sourcing handlers for " + eventType.getName()
                            + ": " + previous + " and " + method);
                }
            }
        }
        if (handlers.isEmpty()) {
            throw new IllegalStateException("No event sourcing handlers on " + aggregateType.getName());
        }
        return Map.copyOf(handlers);
    }
}

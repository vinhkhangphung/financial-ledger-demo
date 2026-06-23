package vn.pvk.financialledgerdemo.infrastructure.eventstore;

import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.EventTypeResolver;

@Component
@RequiredArgsConstructor
public class JsonEventSerializer {

    private final ObjectMapper objectMapper;

    public String serialize(Event event) {
        return objectMapper.writeValueAsString(event);
    }

    public Event deserialize(String eventType, String json) {
        Class<? extends Event> eventClass = EventTypeResolver.resolve(eventType);
        return objectMapper.readValue(json, eventClass);
    }
}

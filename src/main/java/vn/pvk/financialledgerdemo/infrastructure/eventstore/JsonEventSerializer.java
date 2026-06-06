package vn.pvk.financialledgerdemo.infrastructure.eventstore;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.EventTypeResolver;

import java.io.IOException;
import java.io.UncheckedIOException;

@Component
@RequiredArgsConstructor
public class JsonEventSerializer {

    private final ObjectMapper objectMapper;

    public String serialize(Event event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException("Failed to serialize event: " + event.eventType(), e);
        }
    }

    public Event deserialize(String eventType, String json) {
        try {
            Class<? extends Event> eventClass = EventTypeResolver.resolve(eventType);
            return objectMapper.readValue(json, eventClass);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to deserialize event type: " + eventType, e);
        }
    }
}

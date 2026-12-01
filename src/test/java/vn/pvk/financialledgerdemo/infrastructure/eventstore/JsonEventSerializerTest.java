package vn.pvk.financialledgerdemo.infrastructure.eventstore;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class JsonEventSerializerTest {

    @Test
    void roundTripsEventWithoutDuplicatingStreamVersion() {
        var serializer = new JsonEventSerializer(new ObjectMapper());
        AccountCreated event = new AccountCreated(UUID.randomUUID(), UUID.randomUUID().toString(),
                "ACCOUNT", LocalDateTime.parse("2025-01-02T03:04:05"), "Checking", "BANK", "USD");

        String json = serializer.serialize(event);

        assertEquals(event, serializer.deserialize(event.eventType(), json));
        assertFalse(json.contains("aggregateVersion"));
        assertFalse(json.contains("\"version\""));
    }
}

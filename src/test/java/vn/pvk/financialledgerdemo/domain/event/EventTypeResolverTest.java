package vn.pvk.financialledgerdemo.domain.event;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EventTypeResolverTest {

    @Test
    void discoversEventsWithoutRegistration() {
        assertEquals(AutoDiscoveredEvent.class, EventTypeResolver.resolve("AutoDiscoveredEvent"));
        assertEquals(AccountCreated.class, EventTypeResolver.resolve("AccountCreated"));
        assertEquals(TransactionCorrected.class, EventTypeResolver.resolve("TransactionCorrected"));
        assertEquals("AutoDiscoveredEvent", new AutoDiscoveredEvent(null, null, null, null, null, null).eventType());
        assertEquals("AccountCreated", Event.EVENT_TYPE.get(AccountCreated.class));
    }

    @Test
    void usesExplicitTypeOverride() {
        assertEquals(LegacyNamedEvent.class, EventTypeResolver.resolve("LegacyName"));
        assertThrows(IllegalArgumentException.class, () -> EventTypeResolver.resolve("LegacyNamedEvent"));
        assertEquals("LegacyName", new LegacyNamedEvent(null, null, null, null, null, null).eventType());
    }

    @Test
    void rejectsUnknownEventTypes() {
        assertThrows(IllegalArgumentException.class, () -> EventTypeResolver.resolve("MissingEvent"));
        assertThrows(IllegalArgumentException.class, () -> EventTypeResolver.resolve(null));
    }
}

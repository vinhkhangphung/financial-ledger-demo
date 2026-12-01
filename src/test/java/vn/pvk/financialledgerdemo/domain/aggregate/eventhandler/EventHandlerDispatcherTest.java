package vn.pvk.financialledgerdemo.domain.aggregate.eventhandler;

import org.junit.jupiter.api.Test;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.domain.event.AccountRenamed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EventHandlerDispatcherTest {

    @Test
    void discoversAnnotatedMethodsWithoutRegistration() {
        var handlers = EventHandlerDispatcher.scanHandlers(ValidHandlers.class);
        assertEquals(2, handlers.size());
        assertEquals("created", handlers.get(AccountCreated.class).getName());
        assertEquals("renamed", handlers.get(AccountRenamed.class).getName());
    }

    @Test
    void rejectsDuplicateHandlers() {
        assertThrows(IllegalStateException.class,
                () -> EventHandlerDispatcher.scanHandlers(DuplicateHandlers.class));
    }

    @Test
    void rejectsInvalidHandlerSignature() {
        assertThrows(IllegalStateException.class,
                () -> EventHandlerDispatcher.scanHandlers(InvalidHandlers.class));
    }

    private static final class ValidHandlers {
        @EventSourcingHandler
        private void created(AccountCreated event) {
        }

        @EventSourcingHandler
        private void renamed(AccountRenamed event) {
        }
    }

    private static final class DuplicateHandlers {
        @EventSourcingHandler
        private void first(AccountCreated event) {
        }

        @EventSourcingHandler
        private void second(AccountCreated event) {
        }
    }

    private static final class InvalidHandlers {
        @EventSourcingHandler
        private String wrongReturnType(AccountCreated event) {
            return "invalid";
        }
    }
}

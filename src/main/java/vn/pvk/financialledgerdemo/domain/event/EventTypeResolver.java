package vn.pvk.financialledgerdemo.domain.event;

import java.util.Map;

public final class EventTypeResolver {

    private static final Map<String, Class<? extends Event>> EVENT_TYPE_MAP = Map.ofEntries(
            Map.entry(AccountCreated.EVENT_TYPE, AccountCreated.class),
            Map.entry(AccountRenamed.EVENT_TYPE, AccountRenamed.class),
            Map.entry(AccountArchived.EVENT_TYPE, AccountArchived.class),
            Map.entry(IncomeRecorded.EVENT_TYPE, IncomeRecorded.class),
            Map.entry(ExpenseRecorded.EVENT_TYPE, ExpenseRecorded.class),
            Map.entry(TransferRecorded.EVENT_TYPE, TransferRecorded.class),
            Map.entry(TransactionCategorized.EVENT_TYPE, TransactionCategorized.class),
            Map.entry(TransactionCorrected.EVENT_TYPE, TransactionCorrected.class)
    );

    private EventTypeResolver() {
    }

    public static Class<? extends Event> resolve(String eventType) {
        Class<? extends Event> clazz = EVENT_TYPE_MAP.get(eventType);
        if (clazz == null) {
            throw new IllegalArgumentException("Unknown event type: " + eventType);
        }
        return clazz;
    }
}

package vn.pvk.financialledgerdemo.infrastructure.projection;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.domain.event.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Component
@RequiredArgsConstructor
public class ProjectionUpdaterImpl implements ProjectionUpdater {
    private final AccountSummaryRepository repository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void onEvent(RecordedEvent recorded) {
        Event event = recorded.event();
        if (!"ACCOUNT".equals(event.aggregateType())) {
            throw new IllegalArgumentException("Unsupported aggregate type: " + event.aggregateType());
        }
        if (!(event instanceof AccountCreated || event instanceof AccountRenamed
                || event instanceof AccountArchived || event instanceof IncomeRecorded
                || event instanceof ExpenseRecorded || event instanceof TransferRecorded
                || event instanceof TransactionCorrected || event instanceof TransactionCategorized)) {
            throw new IllegalArgumentException("Unknown account event: " + event.eventType());
        }
        var current = repository.findForUpdate(event.aggregateId());
        if (current.isEmpty()) {
            if (!(event instanceof AccountCreated created) || recorded.streamVersion() != 1) {
                throw new IllegalStateException("Account projection must start with AccountCreated at version 1");
            }
            repository.insert(new AccountSummaryProjectionRow(event.aggregateId(), created.name(),
                    created.accountType(), created.currency(), BigDecimal.ZERO, 0, null, false,
                    created.occurredAt(), 1, event.eventId()));
            return;
        }

        AccountSummaryProjectionRow row = current.get();
        if (recorded.streamVersion() <= row.lastStreamVersion()) {
            var appliedId = recorded.streamVersion() == row.lastStreamVersion()
                    ? row.lastEventId()
                    : repository.storedEventId(event.aggregateId(), recorded.streamVersion()).orElse(null);
            if (!event.eventId().equals(appliedId)) {
                throw new IllegalStateException("Conflicting event at stream version " + recorded.streamVersion());
            }
            return;
        }
        if (recorded.streamVersion() != row.lastStreamVersion() + 1) {
            throw new IllegalStateException("Gap in account projection stream for " + event.aggregateId());
        }

        String name = row.name();
        BigDecimal balance = row.balance();
        int count = row.transactionCount();
        LocalDateTime lastActivity = row.lastActivityAt();
        boolean archived = row.archived();
        if (event instanceof AccountRenamed renamed) {
            name = renamed.newName();
        } else if (event instanceof AccountArchived) {
            archived = true;
        } else if (event instanceof IncomeRecorded income) {
            balance = balance.add(income.amount());
            count++;
            lastActivity = later(lastActivity, income.transactionOccurredAt());
        } else if (event instanceof ExpenseRecorded expense) {
            balance = balance.subtract(expense.amount());
            count++;
            lastActivity = later(lastActivity, expense.transactionOccurredAt());
        } else if (event instanceof TransferRecorded transfer) {
            boolean source = event.aggregateId().equals(transfer.fromAccountId());
            boolean destination = event.aggregateId().equals(transfer.toAccountId());
            if (source == destination) {
                throw new IllegalStateException("Transfer event must involve exactly one side of its stream");
            }
            balance = source ? balance.subtract(transfer.amount()) : balance.add(transfer.amount());
            count++;
            lastActivity = later(lastActivity, transfer.transactionOccurredAt());
        } else if (event instanceof TransactionCorrected correction) {
            count++;
            lastActivity = later(lastActivity, correction.correctedAt());
        } else if (!(event instanceof TransactionCategorized)) {
            throw new IllegalStateException("Unsupported account event: " + event.eventType());
        }
        repository.update(new AccountSummaryProjectionRow(row.accountId(), name, row.accountType(),
                row.currency(), balance, count, lastActivity, archived, row.createdAt(),
                recorded.streamVersion(), event.eventId()), row.lastStreamVersion());
    }

    private static LocalDateTime later(LocalDateTime first, LocalDateTime second) {
        if (second == null) {
            throw new IllegalStateException("Transaction event timestamp is missing");
        }
        second = second.truncatedTo(ChronoUnit.MICROS);
        return first == null || second.isAfter(first) ? second : first;
    }
}

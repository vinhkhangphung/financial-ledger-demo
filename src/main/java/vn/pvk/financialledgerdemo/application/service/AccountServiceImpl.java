package vn.pvk.financialledgerdemo.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.ArchiveAccountCommand;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.application.command.RenameAccountCommand;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountId;
import vn.pvk.financialledgerdemo.domain.valueobject.TransactionId;
import vn.pvk.financialledgerdemo.infrastructure.projection.ProjectionUpdater;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Slf4j
@Service
public class AccountServiceImpl implements AccountService {

    private final EventStore eventStore;

    private final ProjectionUpdater projectionUpdater;

    @Override
    public AccountAggregate getAccount(String accountId) {
        List<RecordedEvent> events = eventStore.loadStream(accountId);
        AccountAggregate accountAggregate = AccountAggregate.forRehydration();
        accountAggregate.rehydrate(events);
        return accountAggregate;
    }

    @Override
    public void handle(CreateAccountCommand command) {
        String accountId = AccountId.generate().value();
        AccountAggregate aggregate = AccountAggregate.forCreation();
        Event event = aggregate.createAccount(accountId, command.name(), command.type(), command.currency());
        eventStore.append(accountId, 0, List.of(event));
        projectionUpdater.onEvent(event);
    }

    @Override
    public void handle(RecordBalanceChangeCommand command) {
        AccountAggregate aggregate = getAccount(command.accountId());
        Long expectedVersion = aggregate.getVersion();

        String txId = TransactionId.generate().value();

        Event event;
        if (command.amount().compareTo(BigDecimal.ZERO) > 0) {
            event = aggregate.recordIncome(txId, command.amount(), command.description(),
                    command.category(), command.occurredAt());
        } else if (command.amount().compareTo(BigDecimal.ZERO) < 0) {
            event = aggregate.recordExpense(txId, command.amount().abs(), command.description(),
                    command.category(), command.occurredAt());
        } else {
            throw new IllegalArgumentException("Amount must not be zero");
        }

        eventStore.append(command.accountId(), expectedVersion, List.of(event));
        projectionUpdater.onEvent(event);
    }

    @Override
    public void handle(RenameAccountCommand command) {
        AccountAggregate aggregate = getAccount(command.accountId());
        Long expectedVersion = aggregate.getVersion();
        Event event = aggregate.renameAccount(command.newName());
        eventStore.append(command.accountId(), expectedVersion, List.of(event));
        projectionUpdater.onEvent(event);
    }

    @Override
    public void handle(ArchiveAccountCommand command) {
        AccountAggregate aggregate = getAccount(command.accountId());
        Long expectedVersion = aggregate.getVersion();
        Event event = aggregate.archiveAccount();
        eventStore.append(command.accountId(), expectedVersion, List.of(event));
        projectionUpdater.onEvent(event);
    }

    @Override
    public List<AccountAggregate> getAllAccounts() {
        List<RecordedEvent> allEvents = eventStore.loadAll();
        var aggregateIds = allEvents.stream()
                .map(entry -> entry.event().aggregateId())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        return aggregateIds.stream()
                .map(this::getAccount)
                .toList();
    }
}

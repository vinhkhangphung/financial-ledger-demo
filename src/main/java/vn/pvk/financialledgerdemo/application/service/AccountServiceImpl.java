package vn.pvk.financialledgerdemo.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.ArchiveAccountCommand;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.application.command.RenameAccountCommand;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;
import vn.pvk.financialledgerdemo.domain.valueobject.AccountId;
import vn.pvk.financialledgerdemo.domain.valueobject.TransactionId;
import vn.pvk.financialledgerdemo.infrastructure.projection.ProjectionUpdater;
import vn.pvk.financialledgerdemo.infrastructure.projection.AccountSummaryRepository;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import java.math.BigDecimal;
import java.util.List;

@RequiredArgsConstructor
@Slf4j
@Service
public class AccountServiceImpl implements AccountService {

    private final EventStore eventStore;

    private final ProjectionUpdater projectionUpdater;
    private final AccountSummaryRepository summaryRepository;

    @Override
    public AccountAggregate getAccount(String accountId) {
        List<RecordedEvent> events = eventStore.loadStream(accountId);
        AccountAggregate accountAggregate = AccountAggregate.forRehydration();
        accountAggregate.rehydrate(events);
        return accountAggregate;
    }

    @Override
    @Transactional
    public void handle(CreateAccountCommand command) {
        String accountId = AccountId.generate().value();
        AccountAggregate aggregate = AccountAggregate.forCreation();
        Event event = aggregate.createAccount(accountId, command.name(), command.type(), command.currency());
        appendAndProject(accountId, 0, event);
    }

    @Override
    @Transactional
    public void handle(RecordBalanceChangeCommand command) {
        AccountAggregate aggregate = getAccount(command.accountId());
        long expectedVersion = aggregate.getCommittedVersion();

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

        appendAndProject(command.accountId(), expectedVersion, event);
    }

    @Override
    @Transactional
    public void handle(RenameAccountCommand command) {
        AccountAggregate aggregate = getAccount(command.accountId());
        long expectedVersion = aggregate.getCommittedVersion();
        Event event = aggregate.renameAccount(command.newName());
        appendAndProject(command.accountId(), expectedVersion, event);
    }

    @Override
    @Transactional
    public void handle(ArchiveAccountCommand command) {
        AccountAggregate aggregate = getAccount(command.accountId());
        long expectedVersion = aggregate.getCommittedVersion();
        Event event = aggregate.archiveAccount();
        appendAndProject(command.accountId(), expectedVersion, event);
    }

    @Override
    public List<AccountSummary> listAccountSummaries() {
        return summaryRepository.findAll();
    }

    private void appendAndProject(String accountId, long expectedVersion, Event event) {
        for (RecordedEvent recorded : eventStore.append(accountId, expectedVersion, List.of(event))) {
            projectionUpdater.onEvent(recorded);
        }
    }
}

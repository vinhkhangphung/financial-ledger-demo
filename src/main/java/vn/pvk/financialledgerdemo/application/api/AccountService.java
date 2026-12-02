package vn.pvk.financialledgerdemo.application.api;

import vn.pvk.financialledgerdemo.application.command.ArchiveAccountCommand;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.application.command.RenameAccountCommand;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;

import java.util.List;

public interface AccountService {

    AccountAggregate getAccount(String accountId);

    void handle(CreateAccountCommand command);

    void handle(RecordBalanceChangeCommand command);

    void handle(RenameAccountCommand command);

    void handle(ArchiveAccountCommand command);

    List<AccountSummary> listAccountSummaries();
}

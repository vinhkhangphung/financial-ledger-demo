package vn.pvk.financialledgerdemo.application.api;

import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;

import java.util.List;

/**
 * Service interface for managing account-related operations.
 * This interface provides methods to create, retrieve, and update account information.
 */
public interface AccountService {
    /**
     * Retrieves an account by its unique identifier.
     *
     * @param accountId the unique identifier of the account to retrieve
     * @return the AccountAggregate object corresponding to the given accountId
     */
    AccountAggregate getAccount(String accountId);

    /**
     * Handles the creation of a new account.
     *
     * @param command the command containing the details required to create a new account
     */
    void handle(CreateAccountCommand command);

    /**
     * Handles recording a balance change for an account.
     *
     * @param command the command containing the details of the balance change to record
     */
    void handle(RecordBalanceChangeCommand command);

    /**
     * Retrieves a list of all accounts.
     *
     * @return a list of AccountAggregate objects representing all accounts
     */
    List<AccountAggregate> getAllAccounts();
}

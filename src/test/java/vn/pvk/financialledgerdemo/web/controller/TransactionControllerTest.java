package vn.pvk.financialledgerdemo.web.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.web.form.TransactionForm;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {

    private static final String ACCOUNT_ID = "550e8400-e29b-41d4-a716-446655440001";
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.parse("2026-12-02T10:30");

    @Mock
    AccountService accountService;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new TransactionController(accountService))
                .setValidator(validator)
                .build();
    }

    @Test
    void preselectsAnActiveAccount() throws Exception {
        when(accountService.listAccountSummaries()).thenReturn(List.of(activeAccount()));

        Object form = mvc.perform(get("/transactions/new-income").param("accountId", ACCOUNT_ID))
                .andExpect(status().isOk())
                .andExpect(view().name("transactions/form"))
                .andReturn().getModelAndView().getModel().get("form");

        assertEquals(ACCOUNT_ID, assertInstanceOf(TransactionForm.class, form).accountId());
    }

    @Test
    void incomeSubmissionPassesAPositiveAmountToTheService() throws Exception {
        when(accountService.listAccountSummaries()).thenReturn(List.of(activeAccount()));

        mvc.perform(validPost("/transactions/income"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts/" + ACCOUNT_ID));

        ArgumentCaptor<RecordBalanceChangeCommand> command = ArgumentCaptor.forClass(RecordBalanceChangeCommand.class);
        verify(accountService).handle(command.capture());
        assertEquals(new BigDecimal("100.00"), command.getValue().amount());
        assertEquals(OCCURRED_AT, command.getValue().occurredAt());
    }

    @Test
    void expenseSubmissionPassesANegativeAmountToTheService() throws Exception {
        when(accountService.listAccountSummaries()).thenReturn(List.of(activeAccount()));

        mvc.perform(validPost("/transactions/expense"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts/" + ACCOUNT_ID));

        ArgumentCaptor<RecordBalanceChangeCommand> command = ArgumentCaptor.forClass(RecordBalanceChangeCommand.class);
        verify(accountService).handle(command.capture());
        assertEquals(new BigDecimal("-100.00"), command.getValue().amount());
    }

    @Test
    void invalidFieldsReturnTheFormWithoutWriting() throws Exception {
        when(accountService.listAccountSummaries()).thenReturn(List.of(activeAccount()));

        mvc.perform(post("/transactions/income")
                        .param("accountId", ACCOUNT_ID)
                        .param("amount", "0")
                        .param("description", " ")
                        .param("category", "")
                        .param("occurredAt", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("transactions/form"))
                .andExpect(model().attributeHasFieldErrors("form", "amount", "description", "category", "occurredAt"));

        verify(accountService, never()).handle(org.mockito.ArgumentMatchers.any(RecordBalanceChangeCommand.class));
    }

    @Test
    void archivedAccountCannotBeSelected() throws Exception {
        when(accountService.listAccountSummaries()).thenReturn(List.of(new AccountSummary(
                ACCOUNT_ID, "Checking", "BANK", "VND", BigDecimal.ZERO, 0, null, true)));

        mvc.perform(validPost("/transactions/income"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "accountId"));

        verify(accountService, never()).handle(org.mockito.ArgumentMatchers.any(RecordBalanceChangeCommand.class));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder validPost(String path) {
        return post(path)
                .param("accountId", ACCOUNT_ID)
                .param("amount", "100.00")
                .param("description", "Salary")
                .param("category", "SALARY")
                .param("occurredAt", "2026-12-02T10:30");
    }

    private static AccountSummary activeAccount() {
        AccountAggregate account = AccountAggregate.forCreation();
        account.createAccount(ACCOUNT_ID, "Checking", "BANK", "VND");
        return AccountSummary.from(account);
    }
}

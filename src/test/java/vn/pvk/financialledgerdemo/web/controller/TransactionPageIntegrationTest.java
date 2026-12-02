package vn.pvk.financialledgerdemo.web.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.pvk.financialledgerdemo.testsupport.PostgresIntegrationTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import vn.pvk.financialledgerdemo.domain.event.AccountCreated;
import vn.pvk.financialledgerdemo.infrastructure.projection.AccountSummaryRepository;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@PostgresIntegrationTest
@Transactional
class TransactionPageIntegrationTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    EventStore eventStore;

    @Autowired
    AccountSummaryRepository summaryRepository;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void incomeAndExpenseFormsUpdateTheEventDerivedAccountPage() throws Exception {
        String accountId = createAccount();

        mvc.perform(get("/transactions/new-income").param("accountId", accountId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Record Income")));

        mvc.perform(post("/transactions/income")
                        .param("accountId", accountId)
                        .param("amount", "100.00")
                        .param("description", "Salary")
                        .param("category", "SALARY")
                        .param("occurredAt", "2026-12-02T10:30"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts/" + accountId));

        mvc.perform(post("/transactions/expense")
                        .param("accountId", accountId)
                        .param("amount", "30.00")
                        .param("description", "Lunch")
                        .param("category", "FOOD")
                        .param("occurredAt", "2026-12-02T12:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts/" + accountId));

        mvc.perform(get("/accounts/" + accountId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("70.00 VND")))
                .andExpect(content().string(containsString("Salary")))
                .andExpect(content().string(containsString("Lunch")));

        mvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("70.00 VND")));

        mvc.perform(post("/accounts/" + accountId + "/archive"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/accounts"))
                .andExpect(content().string(containsString("Archived")));
        createAccount();
        mvc.perform(post("/transactions/income")
                        .param("accountId", accountId)
                        .param("amount", "10.00")
                        .param("description", "Late income")
                        .param("category", "SALARY")
                        .param("occurredAt", "2026-12-02T13:00"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("field-error")));
        assertEquals(4, eventStore.loadStream(accountId).size());
    }

    @Test
    void invalidSubmissionShowsFieldErrorsWithoutAppendingAnEvent() throws Exception {
        String accountId = createAccount();

        mvc.perform(post("/transactions/income")
                        .param("accountId", accountId)
                        .param("amount", "0")
                        .param("description", " ")
                        .param("category", "")
                        .param("occurredAt", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("field-error")));

        assertEquals(1, eventStore.loadStream(accountId).size());
    }

    private String createAccount() throws Exception {
        String name = "Checking-" + UUID.randomUUID();
        mvc.perform(post("/accounts")
                        .param("name", name)
                        .param("type", "BANK")
                        .param("currency", "VND"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts"));
        return summaryRepository.findAll().stream()
                .filter(summary -> name.equals(summary.name()))
                .findFirst().orElseThrow().id();
    }
}

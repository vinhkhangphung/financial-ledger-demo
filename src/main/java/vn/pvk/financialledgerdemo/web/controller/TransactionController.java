package vn.pvk.financialledgerdemo.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.RecordBalanceChangeCommand;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.domain.valueobject.Category;
import vn.pvk.financialledgerdemo.web.form.TransactionForm;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private static final List<String> CATEGORIES = List.of(
            Category.FOOD.value(), Category.RENT.value(), Category.TRANSPORT.value(),
            Category.UTILITIES.value(), Category.SALARY.value(), Category.OTHER.value());

    private final AccountService accountService;

    @GetMapping
    public String index() {
        return "redirect:/transactions/new-income";
    }

    @GetMapping("/new-income")
    public String newIncome(@RequestParam(required = false) String accountId, Model model) {
        return showForm(accountId, "income", model);
    }

    @GetMapping("/new-expense")
    public String newExpense(@RequestParam(required = false) String accountId, Model model) {
        return showForm(accountId, "expense", model);
    }

    @PostMapping("/income")
    public String recordIncome(@Valid @ModelAttribute("form") TransactionForm form,
                               BindingResult errors, Model model, RedirectAttributes redirectAttributes) {
        return submit(form, errors, model, redirectAttributes, "income");
    }

    @PostMapping("/expense")
    public String recordExpense(@Valid @ModelAttribute("form") TransactionForm form,
                                BindingResult errors, Model model, RedirectAttributes redirectAttributes) {
        return submit(form, errors, model, redirectAttributes, "expense");
    }

    private String showForm(String accountId, String kind, Model model) {
        List<AccountSummary> accounts = activeAccounts();
        if (accountId != null && !accountId.isBlank()
                && accounts.stream().noneMatch(account -> account.id().equals(accountId))) {
            throw new IllegalArgumentException("Select an active account");
        }
        model.addAttribute("form", new TransactionForm(accountId, null, "", "",
                LocalDateTime.now().withSecond(0).withNano(0)));
        addFormOptions(model, kind, accounts);
        return "transactions/form";
    }

    private String submit(TransactionForm form, BindingResult errors, Model model,
                          RedirectAttributes redirectAttributes, String kind) {
        List<AccountSummary> accounts = activeAccounts();
        if (!errors.hasFieldErrors("accountId")
                && accounts.stream().noneMatch(account -> account.id().equals(form.accountId()))) {
            errors.rejectValue("accountId", "inactive", "Select an active account");
        }
        if (errors.hasErrors()) {
            addFormOptions(model, kind, accounts);
            return "transactions/form";
        }

        BigDecimal signedAmount = "income".equals(kind) ? form.amount() : form.amount().negate();
        accountService.handle(new RecordBalanceChangeCommand(form.accountId(), signedAmount,
                form.description(), form.category(), form.occurredAt()));
        redirectAttributes.addFlashAttribute("successMessage",
                "income".equals(kind) ? "Income recorded." : "Expense recorded.");
        return "redirect:/accounts/" + form.accountId();
    }

    private void addFormOptions(Model model, String kind, List<AccountSummary> accounts) {
        model.addAttribute("accounts", accounts);
        model.addAttribute("categories", CATEGORIES);
        model.addAttribute("kind", kind);
        model.addAttribute("pageTitle", "income".equals(kind) ? "Record Income" : "Record Expense");
    }

    private List<AccountSummary> activeAccounts() {
        return accountService.getAllAccounts().stream()
                .filter(account -> !account.isArchived())
                .map(AccountSummary::from)
                .toList();
    }
}

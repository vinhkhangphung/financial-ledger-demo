package vn.pvk.financialledgerdemo.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.validator.constraints.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.pvk.financialledgerdemo.application.api.AccountService;
import vn.pvk.financialledgerdemo.application.command.ArchiveAccountCommand;
import vn.pvk.financialledgerdemo.application.command.CreateAccountCommand;
import vn.pvk.financialledgerdemo.application.command.RenameAccountCommand;
import vn.pvk.financialledgerdemo.application.dto.AccountSummary;
import vn.pvk.financialledgerdemo.application.dto.TransactionItem;
import vn.pvk.financialledgerdemo.domain.aggregate.AccountAggregate;

import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/accounts")
@RequiredArgsConstructor
@Slf4j
@Validated
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public String list(Model model) {
        List<AccountAggregate> aggregates = accountService.getAllAccounts();
        List<AccountSummary> accounts = aggregates.stream()
                .map(AccountSummary::from)
                .toList();
        model.addAttribute("accounts", accounts);
        return "accounts/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        if (!model.containsAttribute("command")) {
            model.addAttribute("command", new CreateAccountCommand("", "", "VND"));
        }
        return "accounts/new";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("command") CreateAccountCommand command,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.command", bindingResult);
            redirectAttributes.addFlashAttribute("command", command);
            return "redirect:/accounts/new";
        }
        accountService.handle(command);
        redirectAttributes.addFlashAttribute("successMessage", "Account created successfully.");
        return "redirect:/accounts";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable @UUID String id, Model model) {
        AccountAggregate aggregate = accountService.getAccount(id);
        if (aggregate.getAccountId() == null) {
            throw new IllegalArgumentException("Account not found: " + id);
        }
        AccountSummary summary = AccountSummary.from(aggregate);
        List<TransactionItem> transactions = aggregate.getTransactions().values().stream()
                .map(TransactionItem::from)
                .sorted(Comparator.comparing(TransactionItem::occurredAt).reversed())
                .toList();

        model.addAttribute("account", summary);
        model.addAttribute("transactions", transactions);
        if (!model.containsAttribute("renameCommand")) {
            model.addAttribute("renameCommand", new RenameAccountCommand(id, ""));
        }
        return "accounts/detail";
    }

    @PostMapping("/{id}/archive")
    public String archive(@PathVariable String id, RedirectAttributes redirectAttributes) {
        accountService.handle(new ArchiveAccountCommand(id));
        redirectAttributes.addFlashAttribute("successMessage", "Account archived.");
        return "redirect:/accounts/" + id;
    }

    @PostMapping("/{id}/rename")
    public String rename(@PathVariable String id,
                         @Valid @ModelAttribute("renameCommand") RenameAccountCommand renameCommand,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.renameCommand", bindingResult);
            redirectAttributes.addFlashAttribute("renameCommand", renameCommand);
            return "redirect:/accounts/" + id;
        }
        accountService.handle(new RenameAccountCommand(id, renameCommand.newName()));
        redirectAttributes.addFlashAttribute("successMessage", "Account renamed.");
        return "redirect:/accounts/" + id;
    }
}

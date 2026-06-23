package vn.pvk.financialledgerdemo.application.command;

import jakarta.validation.constraints.NotBlank;

public record ArchiveAccountCommand(@NotBlank String accountId) {
}

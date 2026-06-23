package vn.pvk.financialledgerdemo.application.command;

import jakarta.validation.constraints.NotBlank;

public record CreateAccountCommand(@NotBlank String name,
                                   @NotBlank String type,
                                   @NotBlank String currency) {
}

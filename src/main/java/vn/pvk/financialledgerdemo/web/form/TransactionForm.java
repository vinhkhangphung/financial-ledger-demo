package vn.pvk.financialledgerdemo.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.UUID;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionForm(
        @NotBlank @UUID String accountId,
        @NotNull @Positive BigDecimal amount,
        @NotBlank @Size(max = 500) String description,
        @NotBlank String category,
        @NotNull @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime occurredAt) {
}

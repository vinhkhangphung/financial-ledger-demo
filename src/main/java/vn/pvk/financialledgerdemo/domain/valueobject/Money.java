package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import vn.pvk.financialledgerdemo.domain.Validatable;

import java.math.BigDecimal;

@Validatable
public record Money(@NotNull @Positive BigDecimal amount, @NotBlank String currency) {
    public static final String DEFAULT_CURRENCY = "USD";

    public Money {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Money amount must be positive");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Money currency must not be blank");
        }
    }

    public static Money of(BigDecimal amount) {
        return new Money(amount, DEFAULT_CURRENCY);
    }
}

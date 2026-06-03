package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import vn.pvk.financialledgerdemo.domain.Validatable;

import java.math.BigDecimal;

@Validatable
public record Money(@Positive BigDecimal amount, @NotNull String currency) {
    public static final String DEFAULT_CURRENCY = "USD";

    public static Money of(BigDecimal amount) {
        return new Money(amount, DEFAULT_CURRENCY);
    }
}

package vn.pvk.financialledgerdemo.domain.valueobject;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyValidationTest {

    @Test
    void rejectsNullZeroAndNegativeAmounts() {
        for (BigDecimal amount : new BigDecimal[]{null, BigDecimal.ZERO, new BigDecimal("-1.00")}) {
            assertThatThrownBy(() -> new Money(amount, "USD"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Money amount must be positive");
        }
    }

    @Test
    void rejectsNullAndBlankCurrencies() {
        for (String currency : new String[]{null, "", "   "}) {
            assertThatThrownBy(() -> new Money(new BigDecimal("50.00"), currency))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Money currency must not be blank");
        }
    }

    @Test
    void factoryRejectsNullAmountWithoutNullPointerException() {
        assertThatThrownBy(() -> Money.of(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Money amount must be positive");
    }

    @Test
    void allowsValidMoneyAndFactoryResult() {
        assertThatCode(() -> new Money(new BigDecimal("100.00"), "USD"))
                .doesNotThrowAnyException();
        assertThatCode(() -> Money.of(new BigDecimal("200.00")))
                .doesNotThrowAnyException();
    }
}

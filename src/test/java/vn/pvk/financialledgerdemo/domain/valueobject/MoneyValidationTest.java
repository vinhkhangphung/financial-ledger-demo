package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("aspectj")
class MoneyValidationTest {

    @Test
    void shouldRejectNegativeAmountViaValidatable() {
        assertThatThrownBy(() -> new Money(new BigDecimal("-1.00"), "USD"))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("must be greater than 0");
    }

    @Test
    void shouldRejectNullCurrencyViaValidatable() {
        assertThatThrownBy(() -> new Money(new BigDecimal("50.00"), null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void shouldRejectMultipleViolationsViaValidatable() {
        assertThatThrownBy(() -> new Money(new BigDecimal("-5.00"), null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void shouldAllowValidMoneyViaValidatable() {
        assertThatCode(() -> new Money(new BigDecimal("100.00"), "USD"))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldAllowFactoryMethodResultViaValidatable() {
        assertThatCode(() -> Money.of(new BigDecimal("200.00")))
                .doesNotThrowAnyException();
    }
}

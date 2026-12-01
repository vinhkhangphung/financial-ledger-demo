package vn.pvk.financialledgerdemo.domain.valueobject;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DescriptionValidationTest {

    @Test
    void rejectsNullAndBlankText() {
        for (String value : new String[]{null, "", "   "}) {
            assertThatThrownBy(() -> new Description(value))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Description must not be blank");
        }
    }

    @Test
    void rejectsTextLongerThanFiveHundredCharacters() {
        assertThatThrownBy(() -> new Description("x".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Description must be at most 500 characters");
    }

    @Test
    void acceptsTextAtTheLimit() {
        String value = "x".repeat(500);
        assertThat(new Description(value).value()).isEqualTo(value);
    }
}

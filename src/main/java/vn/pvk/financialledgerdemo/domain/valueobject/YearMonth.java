package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import vn.pvk.financialledgerdemo.domain.Validatable;

import java.time.LocalDate;

@Validatable
public record YearMonth(@Min(1) int year, @Min(1) @Max(12) int month) {

    public static YearMonth from(LocalDate date) {
        return new YearMonth(date.getYear(), date.getMonthValue());
    }

    public static YearMonth from(int year, int month) {
        return new YearMonth(year, month);
    }
}

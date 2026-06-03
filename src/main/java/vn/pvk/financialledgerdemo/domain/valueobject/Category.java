package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.NotBlank;
import vn.pvk.financialledgerdemo.domain.Validatable;

@Validatable
public record Category(@NotBlank String value) {

    public static final Category FOOD = new Category("FOOD");
    public static final Category RENT = new Category("RENT");
    public static final Category TRANSPORT = new Category("TRANSPORT");
    public static final Category UTILITIES = new Category("UTILITIES");
    public static final Category SALARY = new Category("SALARY");
    public static final Category OTHER = new Category("OTHER");
}

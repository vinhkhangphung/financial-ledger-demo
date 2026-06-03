package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.pvk.financialledgerdemo.domain.Validatable;

@Validatable
public record Description(@NotNull @Size(max = 500) String value) {
}

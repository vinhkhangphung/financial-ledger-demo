package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import vn.pvk.financialledgerdemo.domain.Validatable;

@Validatable
public record Description(@NotBlank @Size(max = 500) String value) {
    public Description {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Description must not be blank");
        }
        if (value.length() > 500) {
            throw new IllegalArgumentException("Description must be at most 500 characters");
        }
    }
}
